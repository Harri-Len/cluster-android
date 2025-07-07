package com.cluster.screen.home

import android.content.SharedPreferences
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.components.SmallMenuButton
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.prefs.LocalStorage.Companion.AIRTIME_TOPUP
import com.cluster.core.data.prefs.LocalStorage.Companion.BILLS_PAYMENT
import com.cluster.core.data.prefs.LocalStorage.Companion.SAME_BANK_CARD_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.OTHER_BANK_CARD_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.COLLECTION
import com.cluster.core.data.prefs.LocalStorage.Companion.CROSS_BANK_TOKEN_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.DEPOSIT
import com.cluster.core.data.prefs.LocalStorage.Companion.FUNDS_TRANSFER_COMMERCIAL_BANK
import com.cluster.core.data.prefs.LocalStorage.Companion.GOKOLLECT
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.LOCAL_FUNDS_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.TOKEN_WITHDRAWAL
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.delegates.getArrayList
import com.cluster.pos.Platform
import com.cluster.utility.openPageById

@Composable
fun TransactionsScreen(
    fragment: CreditClubFragment,
    institutionConfig: InstitutionConfig,
    composeNavController: NavController,
    preferences: SharedPreferences
) {
    val flows = institutionConfig.flows
    val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 100.dp)
    ) {
        if (Platform.isPOS) {
            item {
                SmallMenuButton(
                    text = "Card Transactions",
                    icon = painterResource(R.drawable.card_transactions),
                    onClick = { fragment.openPageById(R.id.card_withdrawal_button) }
                )
            }
        }
        if (returnedList != null) {
            if ((returnedList.contains(SAME_BANK_CARD_TRANSFER) || returnedList.contains(OTHER_BANK_CARD_TRANSFER)) && Platform.isPOS) {
                item {
                    SmallMenuButton(
                        text = "Card Transfer",
                        icon = painterResource(id = R.drawable.card_transfer_icon),
                        onClick = { composeNavController.navigate(Routes.CardsTransfer)}
                    )
                }
            }
            if (returnedList.contains(DEPOSIT)) {
                item {
                    SmallMenuButton(
                        text = "Deposit",
                        icon = painterResource(R.drawable.deposit_icon),
                        onClick = { fragment.openPageById(R.id.deposit_button) }
                    )
                }
            }
            if (returnedList.contains(TOKEN_WITHDRAWAL) || returnedList.contains(
                    CROSS_BANK_TOKEN_WITHDRAWAL)) {
                item {
                    SmallMenuButton(
                        text = "Token Withdrawal",
                        icon = painterResource(R.drawable.token_withdrawal),
                        onClick = {
                            composeNavController.navigate(Routes.CardlessWithdrawal)
                        }
                    )
                }
            }
            if (flows.ussdWithdrawal != null) {
                item {
                    SmallMenuButton(
                        text = "USSD Withdrawal",
                        icon = painterResource(R.drawable.payday_loan),
                        onClick = {
                            composeNavController.navigate(Routes.UssdWithdrawal)
                        }
                    )
                }
            }
            if (returnedList.contains(BILLS_PAYMENT)) {
                item {
                    SmallMenuButton(
                        text = "Bills Payment",
                        icon = painterResource(R.drawable.funds_transfer_icon),
                        onClick = { fragment.openPageById(R.id.pay_bill_button) }
                    )
                }
            }
            if (returnedList.contains(AIRTIME_TOPUP)) {
                item {
                    SmallMenuButton(
                        text = "Airtime Topup",
                        icon = painterResource(R.drawable.airtime_topup),
                        onClick = { fragment.openPageById(R.id.airtime_button) }
                    )
                }
            }
            if (returnedList.contains(LOCAL_FUNDS_TRANSFER) || returnedList.contains(FUNDS_TRANSFER_COMMERCIAL_BANK)) {
                item {
                    SmallMenuButton(
                        text = "Funds Transfer",
                        icon = painterResource(R.drawable.bills_payment_icon),
                        onClick = { composeNavController.navigate(Routes.FundsTransfer) }
                    )
                }
            }
            if (returnedList.contains(COLLECTION)) {
                item {
                    SmallMenuButton(
                        text = "Collections",
                        icon = painterResource(R.drawable.collections_icon),
                        onClick = { fragment.openPageById(R.id.collection_payment_button) }
                    )
                }
            }
            if(returnedList.contains(GOKOLLECT)){
                item{
                    SmallMenuButton(
                        text = "GoKollect Payment",
                        icon = painterResource(R.drawable.collections_icon),
                        onClick = {
                            composeNavController.navigate(Routes.GoKollect)
                        }
                    )
                }
            }
        }
        else {
            if (!Platform.isPOS && returnedList == null){
                item {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ){
                        Text(
                            text = "No features available for this agent.",
                            modifier = Modifier
                                .padding(start = 16.dp, end = 16.dp)
                                .fillMaxSize(),
                            softWrap = true,
                            style = MaterialTheme.typography.h6,
                            color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}