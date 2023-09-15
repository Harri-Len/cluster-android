package com.cluster.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.authentication.*
import com.cluster.components.NavigationRow
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.model.AdditionalInformation
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.getMessage
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.Toggle
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.*

@Composable
fun SecurityScreen(
    navController: NavController,
    dialogProvider: DialogProvider
){
    val authenticationService : AuthenticationService by rememberRetrofitService()
    var isDialogOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val localStorage: LocalStorage by rememberBean()
    var isTACDialogOpen by remember { mutableStateOf(false) }
    var isOtpDialogOpen by remember {mutableStateOf(false)}
    var otpString by remember{mutableStateOf("")}
    var otpToken by remember{mutableStateOf("")}
    val correlationId by remember{mutableStateOf(UUID.randomUUID().toString())}
    var validateToggleToken by remember{ mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val authRepo = AuthenticationServiceRepository(authenticationService)
    var pin by remember{mutableStateOf("")}
    val appViewModel: AppViewModel = viewModel()
    var isChecked  by remember{mutableStateOf(localStorage.fTTransactionSettings.toBoolean())}

    val confirmPin : suspend CoroutineScope.() -> Unit = confirmPin@{

        val agentPin = dialogProvider.getAgentPin("Enter Pin") ?: ""
        if (agentPin.isBlank()) {
            dialogProvider.showErrorAndWait("Pin cannot be empty")
            return@confirmPin
        }
        if (agentPin.length != 4) {
            dialogProvider.showErrorAndWait("Agent pin must be 4 digits")
            return@confirmPin
        }
        pin = agentPin

        dialogProvider.showProgressBar("Validating Agent Pin")
        val (response,error) = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = "2FA",
            agentSettings = AgentSettingsRequests(type = "TransactionPin", value = agentPin,
                AdditionalInformation(
                    payload = Json.encodeToString(listOf("LFT", "IFT"))
                )),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (error != null){
            dialogProvider.showError(error.getMessage(context))
            return@confirmPin
        }

        if(response == null){
            dialogProvider.showErrorAndWait("Could not send request")
            return@confirmPin
        }

        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                otpToken = response.data?.token.toString()
                isOtpDialogOpen = true
            }
            return@confirmPin
        }
        if (!response.isUssdSuccess()){
            dialogProvider.showErrorAndWait(response.message ?: "Agent transaction pin incorrect")
            return@confirmPin
        }
    }

    val confirmOTP  : suspend CoroutineScope.() -> Unit = confirmOTP@{
        dialogProvider.showProgressBar("Validating OTP")
        val (response,error) = authRepo.authenticate(
            authorization = "Bearer $otpToken",
            operationCode = "2FA",
            correlationId = correlationId,
            agentSettings = AgentSettingsRequests(type = "OTP", value = otpString)
        )
        dialogProvider.hideProgressBar()
        if (error != null){
            dialogProvider.showError(error.getMessage(context))
            return@confirmOTP
        }

        if(response == null){
            dialogProvider.showErrorAndWait("Could not send request")
            return@confirmOTP
        }
        if (response.isUssdSuccess()) {
            validateToggleToken = response.data?.token.toString()

            dialogProvider.showProgressBar("Updating 2FA Settings")
            val (res,err) = authRepo.updateTwoFA(
                status = !isChecked,
                featureCode = listOf("LFT", "IFT"),
                operationCode = "2FA",
                authorization = "Bearer $validateToggleToken",
                correlationId = correlationId
            )
            dialogProvider.hideProgressBar()
            if (err != null){
                dialogProvider.showError(err.getMessage(context))
                return@confirmOTP
            }
            if(res == null){
                dialogProvider.showErrorAndWait("Could not send update 2FA settings. Please contact your admin")
                return@confirmOTP
            }

            if(res.isUssdSuccess()){
                appViewModel.getFTTwoFAStatus(
                    localStorage,authRepo, dialogProvider
                )
                isChecked  = localStorage.fTTransactionSettings.toBoolean()

            navController.navigate(Routes.Security){
                popUpTo(Routes.Security){
                    inclusive = true
                }}
                return@confirmOTP }

            if (!res.isUssdSuccess()){
                dialogProvider.showError("Could not update settings. Please contact your admin")
                return@confirmOTP
            }
        }

        if (!response.isUssdSuccess()){
            dialogProvider.showErrorAndWait(response.message ?: "OTP incorrect, please wait for 30secs and retry")
            return@confirmOTP
        }

    }
    val resendOTP  : suspend CoroutineScope.() -> Unit = resendOTP@{
        isOtpDialogOpen = false
        dialogProvider.showProgressBar("Resending..")
        val (response,error) = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = "2FA",
            agentSettings = AgentSettingsRequests(type = "TransactionPin", value = pin),
            correlationId = correlationId
        )
        dialogProvider.hideProgressBar()

        if(response == null){
            dialogProvider.showErrorAndWait("Could not send request")
            return@resendOTP
        }
        if (error != null){
            dialogProvider.showError(error.getMessage(context))
            return@resendOTP
        }

        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                otpToken = response.data?.token.toString()
                isOtpDialogOpen = true
            }
            return@resendOTP
        }
        if (!response.isUssdSuccess()) {
            dialogProvider.showErrorAndWait(
                response.message ?: "Unable to Send request"
            )
            return@resendOTP
        }

    }

    Column() {
        CreditClubAppBar(title = "", onBackPressed = {   navController.popBackStack()}) {
        }
        LazyColumn(
            modifier = Modifier.weight(1f)
        ) {
            item {
                Text(
                    text = stringResource(R.string.security),
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 20.dp)
                        .fillMaxSize(),
                    softWrap = true,
                    style = MaterialTheme.typography.h6,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                )
            }
            item {
                Toggle(
                    text = "Funds Transfer 2FA",
                    onShowDialog = {
                        isDialogOpen = true
                    },
                    status = isChecked
                )
            }

            item {

                NavigationRow(
                    title = stringResource(R.string.change_password),
                    imageVector = Icons.Outlined.Lock,
                    onClick = {
                        navController.navigate(Routes.ChangePassword)
                    }
                )
            }

            item {
                NavigationRow(
                    title = stringResource(R.string.change_transaction_pin),
                    imageVector = Icons.Outlined.Lock,
                    onClick = {
                        navController.navigate(Routes.PinChange)
                    }
                )
            }
        }
        if(isChecked && isDialogOpen){
             Disable2FA(
                confirm = {
                    isDialogOpen = false
                    coroutineScope.launch {
                        confirmPin()
                    }
                },
                dismiss = {
                    isDialogOpen  = false
                },
                showTermsAndConditions = {isTACDialogOpen = true},
                onDismiss = {isDialogOpen = false}
            )
        }
        else if(!isChecked && isDialogOpen){
            Enable2FA(
            confirm = {
                isDialogOpen = false
                coroutineScope.launch {
                    confirmPin()
                }
            },
            dismiss = {
                isDialogOpen  = false
            },
                showTermsAndConditions = {isTACDialogOpen = true},
                onDismiss = {isDialogOpen = false}
            )
        }
        if(isTACDialogOpen){
            ShowTermsAndCondition(
                onDismiss = {isTACDialogOpen = false
                    isDialogOpen = false
                    navController.navigate(Routes.Security){
                        popUpTo(Routes.Security){
                            inclusive = true
                        }}},
                confirm = {isDialogOpen = true
                            isTACDialogOpen = false},
                dismiss = {
                    isTACDialogOpen = false
                    isDialogOpen = false
                    navController.navigate(Routes.Security) {
                        popUpTo(Routes.Security) {
                            inclusive = true
                        }
                    }
                }
            )
        }
        if(isOtpDialogOpen){
            getOTP(
                onDismiss = { isOtpDialogOpen = false
                    dialogProvider.showError("OTP should not be empty")},
                confirmToken = {isOtpDialogOpen = false
                    coroutineScope.launch{ confirmOTP()
                    otpString = ""} },
                resendToken = {isOtpDialogOpen = false
                       coroutineScope.launch{resendOTP()
                           }},
                value = otpString,
                location = "email address",
                onValueChange = {
                    otpString = it
                },
                dialogProvider = dialogProvider
            )
        }
    }
}