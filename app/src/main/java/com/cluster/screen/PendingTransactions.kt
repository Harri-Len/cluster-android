package com.cluster.screen

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.core.data.api.BillsPaymentService
import com.cluster.core.data.api.CardlessWithdrawalService
import com.cluster.core.data.api.FundsTransferService
import com.cluster.core.data.model.*
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.request.CrossBankRequest
import com.cluster.core.data.request.FundsTransferRequest
import com.cluster.core.type.TransactionType
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.format
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toCurrencyFormat
import com.cluster.core.util.toString
import com.cluster.navigateToReceipt
import com.cluster.pos.printer.ParcelablePrintJob
import com.cluster.receipt.billsPaymentReceipt
import com.cluster.receipt.crossBankTokenReceipt
import com.cluster.receipt.fundsTransferReceipt
import com.cluster.ui.*
import com.cluster.utility.FunctionIds
import com.cluster.utility.FunctionUsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

@Composable
fun PendingTransactions(
    navController: NavController,
    preferences: SharedPreferences
) {
    FunctionUsageTracker(fid = FunctionIds.PENDING_TRANSACTIONS)
    val context = LocalContext.current
    val localStorage: LocalStorage by rememberBean()
    val transactions = remember {
        derivedStateOf { localStorage.pendingTransaction.toList() }
    }
    val coroutineScope = rememberCoroutineScope()
    val dialogProvider by rememberDialogProvider()
    val fundsTransferService: FundsTransferService by rememberRetrofitService()
    val billsPaymentService: BillsPaymentService by rememberRetrofitService()
    val cardlessTokenService: CardlessWithdrawalService by rememberRetrofitService()
    val checkStatus: suspend CoroutineScope.(transaction: PendingTransaction) -> Unit = remember {
        checkStatus@{ transaction ->
            dialogProvider.showProgressBar("Processing")
            val (response, error) = safeRunIO {
                when (transaction.transactionType) {
                    TransactionType.LocalFundsTransfer,
                    TransactionType.FundsTransferCommercialBank,
                    -> {
                        val request = defaultJson.decodeFromString(
                            FundsTransferRequest.serializer(),
                            transaction.requestJson,
                        )
                        fundsTransferService.requery(request, authorization = request.authToken.orEmpty())
                    }
                    TransactionType.BillsPayment,
                    TransactionType.Recharge,
                    -> {
                        val request = defaultJson.decodeFromString(
                            PayBillRequest.serializer(),
                            transaction.requestJson,
                        )
                        billsPaymentService.billPaymentStatus(request)
                    }
                    TransactionType.CrossBankTokenWithdrawal -> {
                        val request = defaultJson.decodeFromString(
                            SubmitTokenRequest.serializer(),
                            transaction.requestJson
                        )
                        cardlessTokenService.confirmToken(
                            channel = "mobile",
                            request
                        )
                    }
                    else -> throw IllegalArgumentException(
                        "requery for ${transaction.transactionType} not supported"
                    )
                }
            }
            dialogProvider.hideProgressBar()

            if (error != null) {
                dialogProvider.showErrorAndWait(error)
                return@checkStatus
            }
            if (response!!.isPending()) {
                dialogProvider.showErrorAndWait(
                    "Transaction Pending",
                    response.responseMessage ?: "Transaction Pending"
                )
                return@checkStatus
            } else {
                localStorage.pendingTransaction.removeAt(transaction.id.toInt())
            }

            val receipt: ParcelablePrintJob = when (transaction.transactionType) {
                TransactionType.LocalFundsTransfer,
                TransactionType.FundsTransferCommercialBank,
                -> {
                    fundsTransferReceipt(
                        context = context,
                        request = defaultJson.decodeFromString(
                            FundsTransferRequest.serializer(),
                            transaction.requestJson,
                        ),
                        transactionDate = Instant.now().toString("dd-MM-yyyy hh:mm"),
                        isSuccessful = response.isSuccessful,
                        reason = response.responseMessage,
                        responseCode = response.responseCode,
                        preferences = preferences
                    )
                }
                TransactionType.BillsPayment,
                TransactionType.Recharge,
                -> {
                    billsPaymentReceipt(
                        context = context,
                        request = defaultJson.decodeFromString(
                            PayBillRequest.serializer(),
                            transaction.requestJson,
                        ),
                        transactionDate = Instant.now().toString("dd-MM-yyyy hh:mm"),
                        response = response as? PayBillResponse,
                        preferences = preferences
                    )
                }
                TransactionType.CrossBankTokenWithdrawal
                -> {
                    crossBankTokenReceipt(
                        context = context,
                        request = defaultJson.decodeFromString(
                            CrossBankRequest.serializer(),
                            transaction.requestJson
                        ),
                        transactionDate = Instant.now().toString("dd-MM-yyyy hh:mm"),
                        isSuccessful = response.isSuccessful,
                        reason = response.responseMessage,
                        customerName = "",
                        preferences = preferences
                    )
                }
                else -> throw IllegalArgumentException(
                    "requery for ${transaction.transactionType} not supported"
                )
            }
            navController.navigateToReceipt(receipt, popBackStack = false)
        }
    }

    ConstraintLayout(modifier = Modifier.fillMaxSize()) {
        val (appBar, list, noDataResponse) = createRefs()

        CreditClubAppBar(
            title = "Pending Transactions",
            onBackPressed = { navController.popBackStack() },
            modifier = Modifier.constrainAs(appBar) {
                top.linkTo(parent.top)
                linkTo(
                    start = parent.start,
                    end = parent.end,
                )
            },
        )
        LazyColumn(
            modifier = Modifier.constrainAs(list) {
                top.linkTo(appBar.bottom)
                linkTo(
                    start = parent.start,
                    end = parent.end,
                )
            },
        ) {
            items(transactions.value, key = { it.id }) {
                TransactionItem(transaction = it, onClick = {
                    coroutineScope.launch { checkStatus(it) }
                })
            }

            item {
                Spacer(modifier = Modifier.size(50.dp))
            }
        }
        if(transactions.value.isEmpty()) {
            Column(
                modifier = Modifier
                    .constrainAs(noDataResponse) {
                        top.linkTo(appBar.bottom)
                        linkTo(
                            start = parent.start,
                            end = parent.end,
                        )
                    }
                    .padding(top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    modifier = Modifier.padding(10.dp),
                    style = MaterialTheme.typography.body2,
                    text = stringResource(id = R.string.transaction_pending)
                )
            }
        }
    }
}

@Composable
private fun TransactionItem(
    transaction: PendingTransaction,
    onClick: () -> Unit,
) {
    val amount = remember { transaction.amount.toCurrencyFormat() }
    val prettyTime = remember { transaction.createdAt.format("MM/dd/uuuu hh:mm:ss") }
    val captionColor = MaterialTheme.colors.onSurface.copy(alpha = 0.52f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${transaction.accountName}, ${transaction.accountNumber}",
                    style = MaterialTheme.typography.subtitle1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                )
                Text(
                    text = "$prettyTime \u2022 ${transaction.transactionType.label}",
                    style = MaterialTheme.typography.caption,
                    color = captionColor,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amount,
                    style = MaterialTheme.typography.subtitle1,
                    color = captionColor,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppTextButton(onClick = onClick) {
                    Text(
                        text = "Check status",
                        color = colorResource(R.color.menuButtonTextColor),
                        style = MaterialTheme.typography.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Divider(startIndent = 16.dp)
    }
}