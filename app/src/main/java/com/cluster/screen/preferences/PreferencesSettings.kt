package com.cluster.screen.preferences

import android.content.SharedPreferences
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.Card
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.authentication.AuthViewModel
import com.cluster.authentication.AuthenticationServiceRepository
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.LWP
import com.cluster.core.data.prefs.LocalStorage.Companion.NFC
import com.cluster.core.data.prefs.LocalStorage.Companion.PAY_WITH_TRANSFER
import com.cluster.core.ui.widget.DialogConfirmParams
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.notification.ringOut
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.ObserveAsEvents
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberDialogProvider
import com.cluster.ui.rememberRetrofitService
import com.cluster.utility.showToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun PreferenceScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    preferences: SharedPreferences,
) {
    val preferenceViewModel: PreferenceViewModel by org.koin.androidx.compose.viewModel()
    val context = LocalContext.current

    ObserveAsEvents(flow = preferenceViewModel.events) {
        when(it) {
            PreferenceEvents.EmailResponse -> TODO()
            is PreferenceEvents.Error -> {
                context.showToast(it.error)
            }
        }
    }

    PreferencesSettings(
        modifier = modifier,
        navController = navController,
        preferences = preferences,
        state = preferenceViewModel.state,
        onAction = { action ->
            preferenceViewModel.onAction(action)
        }
    )
}

@Composable
fun PreferencesSettings(
    modifier: Modifier = Modifier,
    navController: NavController,
    preferences: SharedPreferences,
    state: PreferenceState,
    onAction: (PreferenceAction) -> Unit
) {
    val context = LocalContext.current
    val localStorage: LocalStorage by rememberBean()
    var notificationSoundState by remember { mutableStateOf(localStorage.isNotificationSoundEnabledOrDisabled) }
    var loginWithoutPasswordState by remember { mutableStateOf(localStorage.isLoginWithPasswordEnabled) }
    var isNfcFeatureState by remember { mutableStateOf(localStorage.isNfcEnabledOrDisabled) }
    val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)
    val coroutineScope = rememberCoroutineScope()
    val isNfcEnabledFromFeatureFlagging = returnedList?.contains(NFC) ?: false
    val isLWPEnabledFromFeatureFlagging = returnedList?.contains(PAY_WITH_TRANSFER) ?: false // change to a feature flag for passwordless login
    val authenticationService : AuthenticationService by rememberRetrofitService()
    val authRepo = AuthenticationServiceRepository(authenticationService)
    val authViewModel : AuthViewModel = viewModel()
    var loginPin by remember{ mutableStateOf("") }
    var toggleValue by remember { mutableStateOf(false) }
    val dialogProvider by rememberDialogProvider()

    val validateLoginPin : suspend CoroutineScope.() -> Unit = validateLoginPin@ {
        val collectLoginPin = dialogProvider.getAgentLoginPin("Enter Login Pin") ?: return@validateLoginPin
        if (collectLoginPin.isBlank()) {
            dialogProvider.showErrorAndWait("Pin cannot be empty")
            return@validateLoginPin
        }
        if (collectLoginPin.length != 6) {
            dialogProvider.showErrorAndWait("Login pin must be 6 digits")
            return@validateLoginPin
        }
        loginPin = collectLoginPin

        authViewModel.validateLoginPin(
            loginPin = loginPin,
            dialogProvider = dialogProvider,
            authRepo = authRepo,
            onSuccess = {
                Log.d("toggleValue---", toggleValue.toString())
                loginWithoutPasswordState = toggleValue
                localStorage.isLoginWithPasswordEnabled = toggleValue
            }
        )

    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFEFF0F5))
    ) {
        CreditClubAppBar(
            title = stringResource(R.string.preferences),
            onBackPressed = { navController.navigateUp() },
        )
        if(com.cluster.pos.Platform.deviceType == 7 && isNfcEnabledFromFeatureFlagging) {
            PreferencesItem(
                modifier = modifier,
                preferenceText = stringResource(id = R.string.nfc),
                preferenceTitle = stringResource(id = R.string.nfc_title),
                switch = {
                    Switch(
                        checked = isNfcFeatureState,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colorResource(id = R.color.colorPrimary)
                        ),
                        onCheckedChange = { onCheckedValueChange ->
                            if (!onCheckedValueChange) {
                                val params = DialogConfirmParams(
                                    title = context.getString(R.string.turn_off_nfc),
                                    subtitle = context.getString(R.string.confirm_nfc_off)
                                )
                                dialogProvider.confirmNfc(params) {
                                    onSubmit {
                                        localStorage.isNfcEnabledOrDisabled = false
                                        isNfcFeatureState = false
                                    }
                                    onClose {/* no-op */}
                                }
                            } else {
                                val params = DialogConfirmParams(
                                    title = context.getString(R.string.turn_on_nfc),
                                    subtitle = context.getString(R.string.confirm_nfc_on)
                                )
                                dialogProvider.confirmNfc(params) {
                                    onSubmit {
                                        localStorage.isNfcEnabledOrDisabled = true
                                        isNfcFeatureState = true
                                    }
                                    onClose {/* no-op */}
                                }
                            }
                        }
                    )
                }
            )
        }

//        PreferencesItem(
//            modifier = modifier,
//            preferenceText = stringResource(id = R.string.email_preference_title),
//            preferenceTitle = stringResource(id = R.string.email_preference_text),
//            switch = {
//                if(state.isApiLoading) {
//                    CircularProgressIndicator(
//                        modifier = Modifier
//                            .size(20.dp)
//                    )
//                } else {
//                    Switch(
//                        checked = state.isEmailPreferenceState,
//                        colors = SwitchDefaults.colors(
//                            checkedThumbColor = colorResource(id = R.color.colorPrimary)
//                        ),
//                        onCheckedChange = {
//                            onAction(PreferenceAction.OnEmailPreferenceClick)
//                        }
//                    )
//                }
//            }
//        )

        PreferencesItem(
            preferenceText = stringResource(id = R.string.notification_sound),
            preferenceTitle = stringResource(id = R.string.pay_with_transfer),
            iconButton = {
                IconButton(
                    onClick = { ringOut(context = context) }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.play_sound),
                        contentDescription = "",
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            switch = {
                Switch(
                    checked = notificationSoundState,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colorResource(id = R.color.colorPrimary)
                    ),
                    onCheckedChange = { onCheckedValueChange ->
                        returnedList?.let {
                            if(it.contains(PAY_WITH_TRANSFER).not()){
                                context.showToast(context.getString(R.string.pay_with_transfer_error))
                                return@Switch
                            }
                        }
                        notificationSoundState = onCheckedValueChange
                        localStorage.isNotificationSoundEnabledOrDisabled = onCheckedValueChange
                    }
                )
            }
        )
        if(isLWPEnabledFromFeatureFlagging){
            PreferencesItem(
                preferenceText = stringResource(id = R.string.login),
                preferenceTitle = stringResource(id = R.string.password_to_login),
                iconButton = {},
                switch = {
                    Switch(
                        checked = loginWithoutPasswordState,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colorResource(id = R.color.colorPrimary)
                        ),
                        onCheckedChange = { onCheckedValueChange ->
                            if(loginWithoutPasswordState){
                                dialogProvider.confirm("Disable Login Password"
                                    , "Disabling password login may reduce the security of your account on this terminal. Are you sure you want to proceed?"){
                                    onSubmit {
                                        toggleValue = onCheckedValueChange
                                        coroutineScope.launch {
                                            validateLoginPin()
                                        }
                                    }
                                }
                            }else{
                                Toast.makeText(context, "Password on login enabled...", Toast.LENGTH_LONG).show()
                                loginWithoutPasswordState = onCheckedValueChange
                                localStorage.isLoginWithPasswordEnabled = onCheckedValueChange
                            }
                        }
                    )
                }
            )
        }
    }
}

@Composable
fun PreferencesItem(
    modifier: Modifier = Modifier,
    preferenceText: String,
    preferenceTitle: String,
    iconButton: (@Composable () -> Unit)? = {},
    switch: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .padding(20.dp)
    ) {
        Text(
            text = preferenceTitle,
            color = colorResource(id = R.color.ef_grey),
            fontFamily = FontFamily(Font(R.font.inter_regular)),
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(15.dp))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = preferenceText,
                    color = Color(0xFF495057),
                    fontFamily = FontFamily(Font(R.font.inter_regular)),
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                iconButton?.invoke()
                Spacer(modifier = Modifier.width(5.dp))
                switch()
            }
        }
    }
}