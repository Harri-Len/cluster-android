package com.cluster

import android.content.Intent
import android.content.res.ColorStateList
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.databinding.DataBindingUtil
import com.cluster.databinding.TransactionStatusFragmentBinding
import com.cluster.pos.Platform
import com.cluster.activity.ReceiptActivity
import com.cluster.core.data.model.PendingTransaction
import com.cluster.core.data.response.BackendResponse
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.*
import com.cluster.pos.printer.ParcelablePrintJob
import com.cluster.pos.printer.PosPrinter
import com.cluster.pos.printer.PrintJob
import com.cluster.pos.printer.PrinterStatus
import io.objectbox.Box
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import org.koin.android.ext.android.get
import org.koin.core.parameter.parametersOf

fun CreditClubActivity.startReceiptActivity(receipt: ParcelablePrintJob) {
    val intent = Intent(this, ReceiptActivity::class.java).apply {
        putExtra("receipt", receipt)
    }
    startActivity(intent)
}

suspend inline fun <T : BackendResponse> executeTransaction(
    crossinline fetcher: suspend () -> T?,
    crossinline reFetcher: suspend () -> T?,
    pendingTransaction: PendingTransaction,
    dialogProvider: DialogProvider,
    pendingTransactionsBox: Box<PendingTransaction>,
): SafeRunResult<T?> = coroutineScope {
    var result: SafeRunResult<T?>
    var tryCount = 0
    var pendingTransactionId: Long? = null

    transactionLoop@ while (true) {
        result = if (tryCount == 0) {
            dialogProvider.showProgressBar("Processing")
            safeRunIO(block = fetcher)
        } else {
            dialogProvider.showProgressBar("Verifying Transaction Status\nRetrying....(count = $tryCount)") {
                onClose {
                    dialogProvider.hideProgressBar()
                    this@coroutineScope.cancel()
                }
            }
            safeRunIO(block = reFetcher)
        }
        tryCount++
        val response = result.data

        // Store pending and unconfirmed transaction for requery
        if ((response == null || response.isPending()) && pendingTransactionId == null) {
            pendingTransactionId = pendingTransactionsBox.put(pendingTransaction)
        }

        if (result.isFailure) {
            val error = result.error!!
            if (error.isTimeout() || error.isInternalServerError()) {
                tryCount++
                continue@transactionLoop
            }

            break@transactionLoop
        }

        if (response != null) {
            when {
                response.isSuccess() -> {
                    if (pendingTransactionId != null) {
                        // delete pending transaction once confirmed successful
                        pendingTransactionsBox.remove(pendingTransactionId)
                    }
                    break@transactionLoop
                }
                response.isPendingOnBank() -> {
                    dialogProvider.hideProgressBar()
                    val retry = dialogProvider.getConfirmation(
                        title = "Transaction pending",
                        subtitle = "Check Status?"
                    )
                    if (retry) {
                        continue@transactionLoop
                    } else {
                        break@transactionLoop
                    }
                }
                response.isPendingOnMiddleware() -> {
                    continue@transactionLoop
                }
                response.isFailure() -> {
                    if (pendingTransactionId != null) {
                        // delete pending transaction once confirmed failed
                        pendingTransactionsBox.remove(pendingTransactionId)
                    }
                    break@transactionLoop
                }
            }
        }
    }
    dialogProvider.hideProgressBar()

    return@coroutineScope result
}