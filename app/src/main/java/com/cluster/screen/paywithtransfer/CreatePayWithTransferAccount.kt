package com.cluster.screen.paywithtransfer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.cluster.R
import com.cluster.authentication.AuthViewModel
import com.cluster.authentication.AuthenticationServiceRepository
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.api.PayWithTransferService
import com.cluster.core.data.model.GenerateAccountRequest
import com.cluster.core.data.model.UpdateAccountRequest
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.mask
import com.cluster.core.util.safeRunIO
import com.cluster.ui.CreateAccountButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.ErrorMessage
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberDialogProvider
import com.cluster.ui.rememberRetrofitService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jpos.util.Log
import java.util.UUID

@Composable
fun CreatePayWithTransferAccount(
    accountName: String,
    accountNumber : String,
    navController : NavController,
){
    val authViewModel : AuthViewModel = viewModel()
    val authenticationService : AuthenticationService by rememberRetrofitService()
    val payWithTransferService : PayWithTransferService by rememberRetrofitService()
    val authRepo = AuthenticationServiceRepository(authenticationService)

    var generateAccountRequest : GenerateAccountRequest? by remember { mutableStateOf(null) }
    var updateAccountRequest : UpdateAccountRequest? by remember { mutableStateOf(null) }
    
    val localStorage: LocalStorage by rememberBean()
    val dialogProvider by rememberDialogProvider()
    val coroutineScope = rememberCoroutineScope()

    var agentAccountName by remember { mutableStateOf(accountName) }
    val oldAgentAccountName by remember { mutableStateOf(accountName) }
    val isCreateAccountRequest = remember(accountName, accountNumber) {
       accountName.isBlank() && accountNumber.isEmpty()
    }
    val isEditAccountRequest = remember(accountName, accountNumber){
        accountName.isNotBlank() && accountNumber.isNotEmpty()
    }
    var isOtpValidated by remember { mutableStateOf(false ) }
    var nextCallAuthorizationTokenValue by remember { mutableStateOf("") }
    var finalCallAuthorizationTokenValue by remember { mutableStateOf("") }
    var agentPin by remember { mutableStateOf("") }
    var otpValue by remember { mutableStateOf("") }
    var loadingMessage by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    val correlationId by remember{ mutableStateOf(UUID.randomUUID().toString()) }

    val isOtpRequestComplete by authViewModel.isOtpDialogOpenRtp.collectAsState()
    val isTransactionPinRequest by authViewModel.isTransactionPinDialogOpen.collectAsState()

    val createOrUpdateAgentAccountNumber : suspend CoroutineScope.() -> Unit =
        remember(agentAccountName) {
            createOrUpdateAgentAccountNumber@{
                if(isCreateAccountRequest) {
                    generateAccountRequest =
                        GenerateAccountRequest("", accountName = agentAccountName)
                } else if(isEditAccountRequest){
                    updateAccountRequest = 
                        UpdateAccountRequest(
                            accountName = agentAccountName,
                            accountNumber = accountNumber
                        )
                }
                val response = authViewModel.validateAgentAuthRequest(
                    localStorage = localStorage,
                    dialogProvider = dialogProvider,
                    payload = if(isCreateAccountRequest) Json.encodeToString(generateAccountRequest) else Json.encodeToString(updateAccountRequest),
                    operationCode = "PWT",
                    onSuccess = {},
                    authRepo = authRepo,
                    correlationId = correlationId
                )
                nextCallAuthorizationTokenValue = response.first
                finalCallAuthorizationTokenValue = response.second
            }
        }

    val sendCreateAccountRequest : suspend CoroutineScope.() -> Unit =
        remember(generateAccountRequest){
            sendCreateAccountRequest@{
                generateAccountRequest?.let { request ->
                    dialogProvider.showProgressBar("Generating Account...")
                    val(response, error) = safeRunIO {
                        payWithTransferService.generateAccount(
                            request = request,
                            authorization = "Bearer $finalCallAuthorizationTokenValue"
                        )
                    }
                    if (error != null) {
                        dialogProvider.showError(error.message.toString())
                        return@sendCreateAccountRequest
                    }

                    if (response == null) {
                        dialogProvider.showErrorAndWait("Internal server error, please try again")
                        return@sendCreateAccountRequest
                    }

                    if(!response.isUssdSuccess()) {
                        dialogProvider.showInfo(response.message){
                            navController.navigateUp()
                        }
                    }

                    if (response.isUssdSuccess()) {
                        dialogProvider.showInfo(response.message){
                            navController.navigateUp()
                        }
                    }
                }
            }
        }
    
    val sendUpdateAccountRequest : suspend CoroutineScope.() -> Unit =
        remember(updateAccountRequest){
            sendUpdateAccountRequest@{
                updateAccountRequest?.let { request ->
                    dialogProvider.showProgressBar("Updating Account...")
                    val(response, error) = safeRunIO {
                        payWithTransferService.updateAccount(
                            request = request,
                            authorization = "Bearer $finalCallAuthorizationTokenValue"
                        )
                    }

                    if (error != null) {
                        dialogProvider.showError(error.message.toString())
                        return@sendUpdateAccountRequest
                    }

                    if (response == null) {
                        dialogProvider.showErrorAndWait("Internal server error, please try again")
                        return@sendUpdateAccountRequest
                    }

                    if(!response.isUssdSuccess()) {
                        dialogProvider.showInfo(response.message){
                            navController.navigateUp()
                        }
                    }

                    if (response.isUssdSuccess()) {
                        dialogProvider.showInfo(response.message){
                            navController.popBackStack()
                        }
                    }
                }
            }
        }

    val validateOtp : suspend CoroutineScope.() -> Unit =
        validateOtp@ {
            if (otpValue.isBlank()){
                dialogProvider.showErrorAndWait("An OTP is required")
                return@validateOtp
            }
            if (otpValue.length != 5) {
                dialogProvider.showErrorAndWait("OTP must be 5 digits")
                return@validateOtp
            }

            val response = authViewModel.performValidateOTP(
                dialogProvider = dialogProvider,
                operationCode = "PWT",
                correlationId = correlationId,
                otpToken = nextCallAuthorizationTokenValue,
                otpString = otpValue,
                authRepo = authRepo,
                onSuccess = {
                    coroutineScope.launch {
                        if(finalCallAuthorizationTokenValue.isNotEmpty() && isCreateAccountRequest) {
                            sendCreateAccountRequest()
                        } else if(finalCallAuthorizationTokenValue.isNotEmpty() && isEditAccountRequest) {
                            sendUpdateAccountRequest()
                        }
                    }
                }
            )

            isOtpValidated = true
            finalCallAuthorizationTokenValue = response
        }


    LaunchedEffect(key1 = isTransactionPinRequest) {
        if(isTransactionPinRequest && nextCallAuthorizationTokenValue.isNotBlank()){
            dialogProvider.requestPIN("Enter Transaction Pin"){
                onSubmit { pin->
                    agentPin = pin

                    if (agentPin.length != 4) {
                        return@onSubmit dialogProvider.showError("Agent PIN must be 4 digits") {
                            onClose {
                                nextCallAuthorizationTokenValue = ""
                                authViewModel.close()
                            }
                        }
                    }

                    if (agentPin.isBlank()) {
                        return@onSubmit dialogProvider.showError("Pin cannot be empty"){
                            onClose {
                                nextCallAuthorizationTokenValue = ""
                                authViewModel.close()
                            }
                        }
                    }

                    coroutineScope.launch {
                        val response = authViewModel.validateAgentPinWithNextAuthToken(
                            authorizationToken = nextCallAuthorizationTokenValue,
                            dialogProvider = dialogProvider,
                            payload = if(isCreateAccountRequest) Json.encodeToString(generateAccountRequest) else Json.encodeToString(updateAccountRequest),
                            operationCode = "PWT",
                            onSuccess = {
                                coroutineScope.launch {
                                    if( finalCallAuthorizationTokenValue.isNotEmpty() && isCreateAccountRequest ) {
                                        sendCreateAccountRequest()
                                    } else if(finalCallAuthorizationTokenValue.isNotEmpty() && isEditAccountRequest) {
                                        sendUpdateAccountRequest()
                                    }
                                }
                            },
                            pin = agentPin,
                            authRepo = authRepo,
                            correlationId = correlationId
                        )
                        nextCallAuthorizationTokenValue = response.first
                        finalCallAuthorizationTokenValue = response.second
                    }
                }

                onClose {
                    nextCallAuthorizationTokenValue = ""
                    authViewModel.close()
                }
            }
        }
    }

    Column {
        CreditClubAppBar(
            title = stringResource(R.string.pay_with_transfer),
            onBackPressed = { navController.popBackStack() },
        )
        LazyColumn(
            modifier = Modifier
                .background(MaterialTheme.colors.surface)
        ) {

            if(!isOtpRequestComplete && loadingMessage.isBlank()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        OutlinedTextField(
                            value = agentAccountName,
                            onValueChange = { agentAccountName = it },
                            label = { Text(text = "Account Name") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Text),
                        )
                        if (accountNumber.isNotEmpty()) {
                            OutlinedTextField(
                                value = accountNumber,
                                onValueChange = { },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                singleLine = true,
                                enabled = accountNumber.isEmpty(),
                                shape = RoundedCornerShape(8.dp),
                                colors = TextFieldDefaults.textFieldColors(
                                    backgroundColor = if (accountNumber.isNotEmpty())
                                        Color.LightGray else Color.White,
                                    disabledIndicatorColor = Color.Gray
                                )
                            )
                        }
                    }
                }
            }

            if(isOtpRequestComplete && nextCallAuthorizationTokenValue.isNotBlank() && loadingMessage.isBlank()){
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        OutlinedTextField(
                            value = otpValue,
                            onValueChange = { if (it.length <= 5) otpValue = it },
                            label = { Text(text = "Enter OTP sent to ${localStorage.agentPhone.mask(5,1)}") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        )
                    }
                }
            }

            if (errorMessage.isNotBlank()) {
                item {
                    ErrorMessage(errorMessage)
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
            }

            item {
                CreateAccountButton(
                    onClick = {
                        coroutineScope.launch {
                            if(agentAccountName == oldAgentAccountName) {
                                dialogProvider.showErrorAndWait("Account name has not changed")
                                return@launch
                            } else {
                                when {
                                    isOtpRequestComplete -> validateOtp()
                                    isCreateAccountRequest || isEditAccountRequest -> createOrUpdateAgentAccountNumber()
                                }
                            }
                        }
                }) {
                    Text(
                        text = if (isCreateAccountRequest)
                            "CREATE ACCOUNT" else if (isEditAccountRequest) "EDIT ACCOUNT NAME" else "ENTER OTP",
                        fontSize = 15.sp,
                        fontStyle = FontStyle.Normal,
                        fontWeight = FontWeight.Light,
                        color = Color.White
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}