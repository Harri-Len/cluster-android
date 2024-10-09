package com.cluster.screen.notificationSettings

import android.content.SharedPreferences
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
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.PAY_WITH_TRANSFER
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.notification.ringOut
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.rememberBean
import com.cluster.utility.showToast

@Composable
fun NotificationSettings(
    modifier: Modifier = Modifier,
    navController: NavController,
    preferences: SharedPreferences
) {
    val context = LocalContext.current
    val localStorage: LocalStorage by rememberBean()
    var notificationSoundState by remember { mutableStateOf(localStorage.isNotificationSoundEnabledOrDisabled) }
    val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)

    Column(
        modifier = modifier.background(Color(0xFFEFF0F5))
    ) {
        CreditClubAppBar(
            title = stringResource(R.string.notification_settings),
            onBackPressed = { navController.navigateUp() },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(id = R.string.notification_sound),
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
                        text = stringResource(id = R.string.pay_with_transfer),
                        color = Color(0xFF495057),
                        fontFamily = FontFamily(Font(R.font.inter_regular)),
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            ringOut(context = context)
                        }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.play_sound),
                            contentDescription = "",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Switch(
                        checked = notificationSoundState,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colorResource(id = R.color.black)
                        ),
                        onCheckedChange = { onCheckedValueChange ->
                            returnedList?.let {
                                if(it.contains(PAY_WITH_TRANSFER).not()){
                                    context.showToast("You do not have the Pay with transfer feature enabled.")
                                    return@Switch
                                }
                            }
                            notificationSoundState = onCheckedValueChange
                            localStorage.isNotificationSoundEnabledOrDisabled = onCheckedValueChange
                        }
                    )
                }
            }
        }
    }
}