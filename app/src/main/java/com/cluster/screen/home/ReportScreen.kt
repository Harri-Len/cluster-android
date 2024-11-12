package com.cluster.screen.home

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.cluster.R
import com.cluster.ReportActivity
import com.cluster.components.MenuButton

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReportScreen() {
    val context = LocalContext.current
    SubMenu {
        item {
            MenuButton(
                text = stringResource(R.string.check_report),
                icon = painterResource(R.drawable.medical_report),
                onClick = {
                    val intent = Intent(context, ReportActivity::class.java)
                    context.startActivity(intent)
                }
            )
        }
    }
}