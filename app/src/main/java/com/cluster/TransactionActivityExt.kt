package com.cluster

import android.content.Intent
import com.cluster.activity.ReceiptActivity
import com.cluster.core.data.model.PendingTransaction
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.response.BackendResponse
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.SafeRunResult
import com.cluster.core.util.isInternalServerError
import com.cluster.core.util.isTimeout
import com.cluster.core.util.safeRunIO
import com.cluster.pos.printer.ParcelablePrintJob
import io.objectbox.Box
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope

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
    localStorage : LocalStorage,
//    pendingTransactionsBox: Box<PendingTransaction>,
): SafeRunResult<T?> = coroutineScope {
    var result: SafeRunResult<T?>
    var tryCount = 0
//    var pendingTransactionId: Long? = null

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
        if ((response == null || response.isPending())) {
//            pendingTransactionId = pendingTransactionsBox.put(pendingTransaction)
            localStorage.pendingTransaction.add(pendingTransaction)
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
                    localStorage.pendingTransaction.remove(pendingTransaction)
//                    if (pendingTransactionId != null) {
//                        // delete pending transaction once confirmed successful
////                        pendingTransactionsBox.remove(pendingTransactionId)
//                    }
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
                    localStorage.pendingTransaction.remove(pendingTransaction)
//                    if (pendingTransactionId != null) {
//                        // delete pending transaction once confirmed failed
////                        pendingTransactionsBox.remove(pendingTransactionId)
//                    }
                    break@transactionLoop
                }
            }
        }
    }
    dialogProvider.hideProgressBar()

    return@coroutineScope result
}