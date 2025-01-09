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
import com.cluster.pos.EODActivity
import com.cluster.pos.Platform

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReportScreen() {
    val context = LocalContext.current
    SubMenu {
        item {
            MenuButton(
                text = stringResource(R.string.transaction_report),
                icon = painterResource(R.drawable.ic_cash_out),
                onClick = {
                    val intent = Intent(context, ReportActivity::class.java)
                    context.startActivity(intent)
                }
            )
        }
        if(Platform.isPOS) {
            item {
                MenuButton(
                    text = stringResource(R.string.end_of_day),
                    icon = painterResource(R.drawable.ic_cash_out),
                    onClick = {
                        val intent = Intent(context, EODActivity::class.java)
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}