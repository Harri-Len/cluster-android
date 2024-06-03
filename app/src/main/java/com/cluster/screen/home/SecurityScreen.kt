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
import androidx.compose.ui.res.painterResource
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
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.getMessage
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.Toggle
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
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
    var otpString by remember{mutableStateOf("")}
    val correlationId by remember{mutableStateOf(UUID.randomUUID().toString())}
    val coroutineScope = rememberCoroutineScope()
    val authRepo = AuthenticationServiceRepository(authenticationService)
    var isChecked  by remember{mutableStateOf(localStorage.fTTransactionSettings.toBoolean())}
    val authViewModel : AuthViewModel = viewModel()
    val isOtpDialogOpen = authViewModel.isOtpDialogOpen.value
    var otpToken by remember{mutableStateOf("")}
    var pin by remember{mutableStateOf("")}
    var loginPin by remember{ mutableStateOf("") }
    var validateToggleToken by remember{mutableStateOf("")}


    val confirmPin : suspend CoroutineScope.() -> Unit = confirmPin@{
        val agentPin = dialogProvider.getAgentPin("Enter Pin") ?: return@confirmPin
        if (agentPin.isBlank()) {
            dialogProvider.showErrorAndWait("Pin cannot be empty")
            return@confirmPin
        }
        if (agentPin.length != 4) {
            dialogProvider.showErrorAndWait("Agent pin must be 4 digits")
            return@confirmPin
        }
        pin = agentPin
        val response = authViewModel.validateAgentPin(
           localStorage = localStorage,
           dialogProvider = dialogProvider,
           authRepo = authRepo,
           payload = Json.encodeToString(listOf("LFT", "IFT")),
           onSuccess  = {},
           correlationId = correlationId,
           operationCode = "2FA",
           pin = agentPin
        )

        validateToggleToken = response.second
        otpToken = response.first
    }

    val updateSettings : suspend CoroutineScope.() -> Unit = updateSettings@{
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
            return@updateSettings
        }
        if(res == null){
            dialogProvider.showErrorAndWait("Could not send update 2FA settings. Please contact your admin")
            return@updateSettings
        }
        if(res.isUssdSuccess()){
            val status = authViewModel.getFTTwoFAStatus(
                localStorage,authRepo, dialogProvider
            )
            isChecked  = status
            navController.navigate(Routes.Security){
                popUpTo(Routes.Security){
                    inclusive = true
                }}
            return@updateSettings }

        if (!res.isUssdSuccess()){
            dialogProvider.showError("Could not update settings. Please contact your admin")
            return@updateSettings
        }
    }

    val confirmOTP  : suspend CoroutineScope.() -> Unit = confirmOTP@{
        if (otpString.isBlank()){
            dialogProvider.showErrorAndWait("An OTP is required")
            return@confirmOTP
        }
        if (otpString.length != 5) {
            dialogProvider.showErrorAndWait("OTP must be 5 digits")
            return@confirmOTP
        }
        val response = authViewModel.performValidateOTP(
            dialogProvider = dialogProvider,
            authRepo = authRepo,
            onSuccess  = {
                coroutineScope.launch {
                    updateSettings()
                } },
            correlationId = correlationId,
            otpString = otpString,
            operationCode = "2FA",
            otpToken = otpToken
        )
        validateToggleToken = response

    }

    val resendOTP  : suspend CoroutineScope.() -> Unit = resendOTP@{
       val response =  authViewModel.performResendOTP(
            localStorage = localStorage,
            dialogProvider = dialogProvider,
            authRepo = authRepo,
            payload = Json.encodeToString(listOf("LFT", "IFT")),
            correlationId = correlationId,
            pin = pin,
            operationCode = "2FA"
        )
        otpToken = response
    }

    val validateLoginPin : suspend CoroutineScope.() -> Unit = validateLoginPin@ {
        val collectLoginPin = dialogProvider.getAgentLoginPin("Enter Login Pin") ?: return@validateLoginPin
        if (collectLoginPin.isBlank()) {
            dialogProvider.showErrorAndWait("Pin cannot be empty")
            return@validateLoginPin
        }
        if (collectLoginPin.length != 6) {
            dialogProvider.showErrorAndWait("Transaction pin must be 6 digits")
            return@validateLoginPin
        }
        loginPin = collectLoginPin

        authViewModel.validateLoginPin(
            loginPin = loginPin,
            dialogProvider = dialogProvider,
            authRepo = authRepo,
            onSuccess = { navController.navigate( Routes.ResetTransactionPin ) }
        )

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
            if(!localStorage.isSubAgent.toBoolean()) {
                item {
                    Toggle(
                        text = "Funds Transfer 2FA",
                        titleDescription = "Setup 2FA for funds transfer",
                        onShowDialog = {
                            isDialogOpen = true
                        },
                        status = isChecked
                    )
                }
            }

            item {
                NavigationRow(
                    title = stringResource(R.string.change_transaction_pin),
                    titleDescription = "Update your transaction pin",
                    painter = painterResource(id = R.drawable.padlock_icon),
                    onClick = { navController.navigate(Routes.PinChange) }
                )
            }

            item {
                NavigationRow(
                    title = stringResource(R.string.change_password),
                    titleDescription = "Update your login pin",
                    painter = painterResource(id = R.drawable.padlock_icon),
                    onClick = {
                        navController.navigate(Routes.ChangePassword)
                    }
                )
            }

//            item {
//                NavigationRow(
//                    title = stringResource(R.string.reset_transaction_pin),
//                    titleDescription = "Reset your transaction pin",
//                    painter = painterResource(id = R.drawable.padlock_icon),
//                    onClick = {
//                        coroutineScope.launch { validateLoginPin() }
//                    }
//                )
//            }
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
                onDismiss = {
                    authViewModel.isOtpDialogOpen.value = false
                    dialogProvider.showError("An OTP is required") },
                confirmToken = {
                    coroutineScope.launch{
                        confirmOTP()
                        otpString = ""
                    }},
                resendToken = {
                    coroutineScope.launch{
                        resendOTP()
                    }},
                value = otpString,
                location = if (localStorage.isSubAgent.toBoolean())  "super agent email address" else "email address",
                onValueChange = {
                    otpString = it
                },
               dialogProvider = dialogProvider
            )
        }
    }
}