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
import com.cluster.authentication.Disable2FA
import com.cluster.authentication.Enable2FA
import com.cluster.authentication.getOTP
import com.cluster.components.HomeAppBar
import com.cluster.components.NavigationRow
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.ui.Toggle
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch


@Composable
fun SecurityScreen(
    navController: NavController,
){
    val authenticationService : AuthenticationService by rememberRetrofitService()
    var isDialogOpen by remember { mutableStateOf(false) }
    val localStorage: LocalStorage by rememberBean()
    val isChecked = localStorage.fTTransactionSettings!!.toBoolean()
    var isOtpDialogOpen by remember { mutableStateOf(false) }
    var isOTPValid by remember { mutableStateOf(false) }
    var otpString by remember{mutableStateOf("")}
    val coroutineScope = rememberCoroutineScope()

    val confirmToken : suspend CoroutineScope.() -> Unit = {

    }

    Column() {
        HomeAppBar(mainNavController = navController, title = "") {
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
                    isOtpDialogOpen = true
                },
                dismiss = {
                    isDialogOpen  = false
                },
                showTermsAndConditions = {},
                onDismiss = {isDialogOpen = false}
            )
        }
        else if(!isChecked && isDialogOpen){
            Enable2FA(
            confirm = {
                isDialogOpen = false
                isOtpDialogOpen = true
            },
            dismiss = {
                isDialogOpen  = false
            },
                showTermsAndConditions = {},
                onDismiss = {isDialogOpen = false}
            )
        }
        if(isOtpDialogOpen){
            getOTP(
                onDismiss = { isOtpDialogOpen = false
                            isOTPValid = false},
                confirmToken = {
                    isOTPValid = true
                    navController.navigate(Routes.Security){
                    popUpTo(Routes.Security){
                        inclusive = true
                    }}
                    isOtpDialogOpen = false
                    coroutineScope.launch {
                      confirmToken()
                    } },
                resendToken = { isOtpDialogOpen = false },
                value = otpString,
                onValueChange = {
                    otpString = it
                }
            )
        }
    }
}