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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.authentication.*
import com.cluster.components.NavigationRow
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.Toggle
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.*

@Composable
fun SecurityScreen(
    navController: NavController,
    dialogProvider: DialogProvider
){
    val authenticationService : AuthenticationService by rememberRetrofitService()
    var isDialogOpen by remember { mutableStateOf(false) }
    val localStorage: LocalStorage by rememberBean()
    val isChecked = localStorage.fTTransactionSettings!!.toBoolean()
    var isTACDialogOpen by remember { mutableStateOf(false) }
    var isOtpDialogOpen by remember {mutableStateOf(false)}
    var isOTPValid by remember { mutableStateOf(false) }
    var otpString by remember{mutableStateOf("")}
    var otpToken by remember{mutableStateOf("")}
    val correlationId by remember{mutableStateOf(UUID.randomUUID().toString())}
    var validateToggleToken by remember{ mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val authRepo = AuthenticationServiceRepository(authenticationService)
    var pin by remember{mutableStateOf("")}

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
        val response = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = "2FA",
            agentSettings = AgentSettingsRequests(type = "TransactionPin", value = agentPin),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (response.isSuccessful == true) {
            if (response.data?.next == "OTP") {
                otpToken = response.data?.token.toString()
                isOtpDialogOpen = true
            }
            return@confirmPin
        }
        if (response.isSuccessful != true){
            dialogProvider.showErrorAndWait(response.message ?: "Agent transaction pin incorrect")
            return@confirmPin
        }
    }

    val confirmOTP  : suspend CoroutineScope.() -> Unit = confirmOTP@{
        dialogProvider.showProgressBar("Validating OTP")
        val response = authRepo.authenticate(
            authorization = "Bearer $otpToken",
            operationCode = "FT",
            correlationId = correlationId,
            agentSettings = AgentSettingsRequests(type = "OTP", value = otpString))
        dialogProvider.hideProgressBar()

        if (response.isSuccessful == true) {
            validateToggleToken = response.data?.token.toString()

            dialogProvider.showProgressBar("Updating 2FA Settings")
            val res = authRepo.updateTwoFA(
                status = !isChecked,
                featureCode = "FT",
                operationCode = "FT",
                authorization = "Bearer $validateToggleToken",
                correlationId = correlationId
            )
            dialogProvider.hideProgressBar()

            if(res.isSuccessful == true){
                isOTPValid = true
                val result = authRepo.getAgentSettings(
                agentCode = localStorage.agent?.agentCode!!,
                authorization = "Bearer ${localStorage.authorizationToken}")

            if (result.isSuccessful == true) {
                localStorage.agentFTSettings = result.data?.find { it["Code"] == "FT" }
            }
                dialogProvider.showSuccess("Settings Updated successfully")
                isOTPValid = true
            navController.navigate(Routes.Security){
                popUpTo(Routes.Security){
                    inclusive = true
                }}
                return@confirmOTP
        }
            }
        if (response.isSuccessful != true){
            dialogProvider.showErrorAndWait(response.message ?: "OTP incorrect, please wait for 30secs and retry")
            return@confirmOTP
        }

    }
    val resendOTP  : suspend CoroutineScope.() -> Unit = resendOTP@{
        isOtpDialogOpen = false
        dialogProvider.showProgressBar("Resending..")
        val response = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = "2FA",
            agentSettings = AgentSettingsRequests(type = "TransactionPin", value = pin),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (response.isSuccessful == true) {
            if (response.data?.next == "OTP") {
                otpToken = response.data?.token.toString()
                isOtpDialogOpen = true
            }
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
                    isOTPValid = isOTPValid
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
                onDismiss = {isTACDialogOpen = false},
                confirm = {isDialogOpen = true
                            isTACDialogOpen = false},
                dismiss = {isTACDialogOpen = false}
            )
        }
        if(isOtpDialogOpen){
            getOTP(
                onDismiss = { isOtpDialogOpen = false },
                confirmToken = {isOtpDialogOpen = false
                    coroutineScope.launch{ confirmOTP()}},
                resendToken = {isOtpDialogOpen = false
                       coroutineScope.launch{resendOTP()}},
                value = otpString,
                onValueChange = {
                    otpString = it
                }
            )
        }
    }
}