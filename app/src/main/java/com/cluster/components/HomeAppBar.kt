package com.cluster.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.Badge
import androidx.compose.material.BadgedBox
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogConfirmParams
import com.cluster.fragment.NotificationViewModel
import com.cluster.pos.Platform
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberDialogProvider
import com.google.accompanist.insets.statusBarsHeight

@Composable
fun HomeAppBar(
    mainNavController: NavController,
    title: String,
    navigationIcon: @Composable () -> Unit,
    isNfcEnabledFromFeatureFlagging : Boolean
) {
    val appBarColor = MaterialTheme.colors.surface.copy(alpha = 0.87f)
    val notificationViewModel: NotificationViewModel = viewModel()
    val badgeCount by notificationViewModel.totalNotification.collectAsState()
    val notifications by notificationViewModel.notificationList.collectAsState()
    val localStorage: LocalStorage by rememberBean()
    var isNfcFeatureState by remember { mutableStateOf(localStorage.isNfcEnabledOrDisabled) }
    val dialogProvider by rememberDialogProvider()

    // Calculate the badgeValue based on the notifications
    val badgeValue = remember(badgeCount, notifications) {
        badgeCount - notifications.count { it.isRead == true }
    }

    Spacer(
        Modifier
            .background(appBarColor)
            .fillMaxWidth()
            .statusBarsHeight()
    )
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.h5,
                )
                Spacer(
                    modifier = Modifier
                        .weight(1f),
                )
                if(Platform.deviceType == 7 && isNfcEnabledFromFeatureFlagging) {
                    Image(
                        painter = painterResource(id = R.drawable.nfc),
                        modifier = Modifier
                            .size(20.dp)
                            .background(colorResource(id = R.color.menuBackground)),
                        contentDescription = ""
                    )
                    Switch(
                        checked = isNfcFeatureState,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colorResource(id = R.color.colorPrimary)
                        ),
                        onCheckedChange = { onCheckedValueChange ->
                            if (!onCheckedValueChange) {
                                val params = DialogConfirmParams(
                                    title = "Turn off NFC",
                                    subtitle = "Confirm NFC off? Customers must insert their cards."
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
                                    title = "Turn on NFC",
                                    subtitle = "Confirm NFC on? Customers can tap cards to pay."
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
                BadgedBox(
                    modifier = Modifier
                        .padding(15.dp)
                        .clickable { mainNavController.navigate(R.id.home_to_notifications) },
                    badge = {
                        if(badgeValue > 0){
                            Badge{
                                Text(
                                    text = badgeValue.toString(),
                                    color = Color.White
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colors.primary.copy(0.52f),
                    )
                }
            }
        },
        backgroundColor = MaterialTheme.colors.surface.copy(alpha = 0f),
        navigationIcon = navigationIcon,
        elevation = 0.dp
    )
}