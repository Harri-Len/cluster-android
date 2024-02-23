package com.cluster.pos

import android.os.Bundle
import android.view.MenuItem
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cluster.pos.models.PosNotification
import com.cluster.pos.models.view.NotificationViewModel
import com.cluster.pos.util.CurrencyFormatter
import com.cluster.core.data.api.retrofitService
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.safeRunIO
import com.cluster.pos.api.PosApiService
import com.cluster.pos.models.SinglePosNotification
import com.cluster.pos.models.mapper.convertToPosNotificationModel
import com.cluster.ui.theme.CreditClubTheme
import com.google.accompanist.insets.ProvideWindowInsets
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class UnsettledTransactionsActivity : CreditClubActivity() {
    private val viewModel: NotificationViewModel by viewModels()
    private val posApiService: PosApiService by retrofitService()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CreditClubTheme {
                ProvideWindowInsets {
                    UnsettledTransactionsContent()
                }
            }
        }
    }

    @Composable
    private fun UnsettledTransactionsContent() {
        val unsettledTransactions = remember { viewModel.singlePosNotificationDao.allAsync() }
        val transactions = unsettledTransactions.collectAsState(emptyList())
        LazyColumn(
            modifier = Modifier.background(MaterialTheme.colors.surface),
        ) {
            items(transactions.value ?: emptyList(), key = { it.id }) {
                Column {
                    TransactionItem(transaction = it, onSettle = ::onSettle)
                    Divider(startIndent = 16.dp)
                }
            }
        }
    }

    private fun onSettle(posNotification: SinglePosNotification) {
        mainScope.launch { settleTransaction(posNotification) }
    }

    private suspend fun settleTransaction(notification: SinglePosNotification) {
        dialogProvider.showProgressBar(getString(R.string.settling))
        val (response, error) = safeRunIO {
            posApiService.initiateCardWithdrawalNotification(
                notification.convertToPosNotificationModel(),
                "Bearer ${localStorage.authorizationToken}"
            )
        }

        if (error != null) return dialogProvider.showError(error)

        if (response!!.isSuccessful) safeRunIO {
            viewModel.deleteNotification(notification)
        } else {
            return dialogProvider.showError(
                response.message ?: getString(R.string.a_network_error_occurred)
            )
        }
        dialogProvider.hideProgressBar()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}

@Composable
private inline fun TransactionItem(
    transaction: SinglePosNotification,
    crossinline onSettle: (SinglePosNotification) -> Unit
) {
    val amount = remember { CurrencyFormatter.format(transaction.amount?.times(100).toString()) }
    val captionColor = MaterialTheme.colors.onSurface.copy(alpha = 0.52f)
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${transaction.maskedPan}, ${transaction.cardHolderName}",
                style = MaterialTheme.typography.subtitle1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
            Text(
                text = "${transaction.dateTimeOfTransaction} \u2022 ${transaction.reference}",
                style = MaterialTheme.typography.caption,
                color = captionColor,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amount,
                style = MaterialTheme.typography.subtitle1,
                color = captionColor,
                modifier = Modifier.padding(start = 4.dp)
            )
            TextButton(onClick = { onSettle(transaction) }) {
                Text(text = stringResource(R.string.settle))
            }
        }
    }
}

@Preview
@Composable
private fun TransactionItemPreview() {
    TransactionItem(transaction = SinglePosNotification(
        maskedPan = "523453****1702",
        cardHolderName = "IFEDAYO/ADEKOYA",
        reference = "0234776277728",
        dateTimeOfTransaction = "2024-02-23T12:23:092Z"
    ),
        onSettle = {}
    )
}