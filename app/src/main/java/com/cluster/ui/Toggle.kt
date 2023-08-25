package com.cluster.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.dp
import com.cluster.core.data.prefs.LocalStorage

@Composable
fun Toggle(
    text : String,
    onShowDialog : () -> Unit,
    isOTPValid : Boolean
) {
    var currentCheckedValue by remember{mutableStateOf(false)}
    val localStorage: LocalStorage by rememberBean()
    var isChecked by remember{mutableStateOf(localStorage.fTTransactionSettings.toBoolean())}

    LaunchedEffect(isOTPValid){
        if(isOTPValid) {
            localStorage.fTTransactionSettings = currentCheckedValue.toString()
        }
        else{
            isChecked = localStorage.fTTransactionSettings.toBoolean()
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row (
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
                ) {
            Image(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
               colorFilter = ColorFilter.tint(MaterialTheme.colors.onSurface.copy(0.6f)),
                modifier = Modifier
                    .padding(16.dp)
                    .size(24.dp),
            )


            Text(
                modifier = Modifier.padding(10.dp),
                color = MaterialTheme.colors.onSurface.copy(0.6f),
                style = MaterialTheme.typography.body1,
                text=text
            )
        }

        Switch(
            checked = isChecked,
            onCheckedChange = {
                currentCheckedValue = it
                onShowDialog()
            }
        )
    }
}

//@Preview
//@Composable
//fun ToggleExamplePreview() {
//    Toggle(
//        "Disbale 2FA"
//    )
//}
