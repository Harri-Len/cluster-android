package com.cluster.screen.resettransactionpin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.authentication.AuthViewModel
import com.cluster.authentication.AuthenticationServiceRepository
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.model.ResetTransactionPin
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.util.mask
import com.cluster.ui.AppCTButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.ErrorMessage
import com.cluster.ui.Loading
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberDialogProvider
import com.cluster.ui.rememberRetrofitService
import com.cluster.utility.FunctionIds
import com.cluster.utility.FunctionUsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private const val PASSWORD_LENGTH = 4

@Composable
fun ResetTransactionPinScreen(
    navController: NavController
) {
    FunctionUsageTracker(FunctionIds.RESET_TRANSACTION_PIN)

    val dialogProvider by rememberDialogProvider()
    var loginPin by remember { mutableStateOf("") }
    var otpValue by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    var loadingMessage by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    val correlationId by remember{ mutableStateOf(UUID.randomUUID().toString()) }

    val localStorage: LocalStorage by rememberBean()

    var resetTransactionPinRequest : ResetTransactionPin? by remember { mutableStateOf( null) }

    val authViewModel : AuthViewModel = viewModel()
    val authenticationService : AuthenticationService by rememberRetrofitService()
    val authRepo = AuthenticationServiceRepository(authenticationService)

    var isOtpValidated by remember { mutableStateOf(false ) }
    var nextCallAuthorizationTokenValue by remember { mutableStateOf("") }
    var finalCallAuthorizationTokenValue by remember { mutableStateOf("") }
    val isOtpRequestComplete by authViewModel.isOtpDialogOpenRtp.collectAsState()

    val enableResetOtpButton = remember(loginPin, confirmPin) {
        with(loginPin){
            this.length == 4 && confirmPin.length == this.length
        }
    }

    val enableValidateOtpButton = remember(otpValue) {
        with(otpValue){
            this.isNotBlank() && this.length == 5
        }
    }

    val enterPinMismatch = remember(loginPin, confirmPin){
        with(loginPin){
            this.length == confirmPin.length && confirmPin != loginPin
        }
    }

    val validateAgentAuthRequest : suspend CoroutineScope.() -> Unit =
        remember(loginPin, confirmPin) {
            validateAgentAuthRequest@ {
                resetTransactionPinRequest = ResetTransactionPin(newPin = loginPin, confirmNewPin = confirmPin)
                val response = authViewModel.validateAgentAuthRequestForRTP(
                    localStorage = localStorage,
                    dialogProvider = dialogProvider,
                    payload = Json.encodeToString(resetTransactionPinRequest),
                    operationCode = "RTP",
                    onSuccess = {},
                    authRepo = authRepo,
                    correlationId = correlationId
                )

                nextCallAuthorizationTokenValue = response.first
                finalCallAuthorizationTokenValue = response.second
            }
        }

    val resetTransactionPinServerRequest : suspend CoroutineScope.() -> Unit =
        remember(resetTransactionPinRequest){
            resetTransactionPinServerRequest@{
                authViewModel.resetTransactionPin(
                    resetTransactionPin = resetTransactionPinRequest!!,
                    authorizationToken = finalCallAuthorizationTokenValue,
                    dialogProvider = dialogProvider,
                    authRepo = authRepo,
                    onSuccess = { navController.popBackStack() }
                )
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
                operationCode = "RTP",
                correlationId = correlationId,
                otpToken = nextCallAuthorizationTokenValue,
                otpString = otpValue,
                authRepo = authRepo,
                onSuccess = {
                    coroutineScope.launch {
                        resetTransactionPinServerRequest()
                    }
                }
            )

            isOtpValidated = true
            finalCallAuthorizationTokenValue = response
        }


    Column {
        CreditClubAppBar(
            title = stringResource(R.string.reset_transaction_pin),
            onBackPressed = { navController.popBackStack() },
        )
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (loadingMessage.isNotBlank()) {
                item {
                    Loading(message = loadingMessage)
                }
                return@LazyColumn
            }
            if(!isOtpRequestComplete && loadingMessage.isBlank()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        OutlinedTextField(
                            value = loginPin,
                            onValueChange = { if (it.length <= PASSWORD_LENGTH) loginPin = it },
                            label = { Text(text = "Enter New PIN") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= PASSWORD_LENGTH) confirmPin = it },
                            label = { Text(text = "Confirm PIN") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                        )
                    }
                }
            }
            errorMessage = if(enterPinMismatch) "Pin Mismatch, please try again"  else ""

            if(isOtpRequestComplete && nextCallAuthorizationTokenValue.isNotBlank() && loadingMessage.isBlank()){
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        OutlinedTextField(
                            value = otpValue,
                            onValueChange = { if (it.length <= 5) otpValue = it },
                            label = { Text(text = "Insert OTP sent to ${localStorage.agentPhone.mask(5,1)}") },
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
        }
        if (loadingMessage.isBlank()) {
            AppCTButton(
                onClick = {
                    coroutineScope.launch {
                        when {
                            isOtpRequestComplete -> validateOtp()
                            else -> validateAgentAuthRequest()
                        }
                    }
                },
                isEnabled = when {
                    isOtpRequestComplete -> ( enableValidateOtpButton && errorMessage.isBlank() )
                    else -> ( enableResetOtpButton && errorMessage.isBlank() )
                }
            ) {
                Text(
                    text = when {
                        isOtpRequestComplete -> stringResource(R.string.validate_otp)
                        else -> stringResource(id = R.string.reset_pin)
                    }
                )
            }

            Text(
                text = "Cancel",
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
                    .clickable {
                        navController.popBackStack()
                    }
                    .align(Alignment.CenterHorizontally),
                color = Color.Black,
                textAlign = TextAlign.Center
            )
        }
    }
}