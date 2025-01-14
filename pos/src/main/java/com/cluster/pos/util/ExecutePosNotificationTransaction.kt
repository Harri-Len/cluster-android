package com.cluster.pos.util

import androidx.compose.runtime.MutableState
import com.cluster.core.data.model.CardWithdrawalStatusResponse
import com.cluster.core.data.response.PosNotificationModelResponse
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.SafeRunResult
import com.cluster.core.util.isInternalServerError
import com.cluster.core.util.isTimeout
import com.cluster.core.util.safeRunIO
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

suspend inline fun <T : PosNotificationModelResponse> executePosNotificationTransaction(
    crossinline fetcher: suspend () -> T?,
    crossinline reFetcher: suspend () -> T?,
    isSettlementTime: Boolean = false,
    dialogProvider: DialogProvider?,
    ): SafeRunResult<T?> = coroutineScope {
        var result: SafeRunResult<T?> = SafeRunResult(Exception("Result not initialized"))
        var tryCount = 0

        transactionLoop@ while (tryCount < 3) {
            result = if (tryCount == 0) {
//                if(!isSettlementTime) {
////                    dialogProvider?.showProgressBar("Initiating Transaction..")
//                }
                safeRunIO(block = fetcher)
            } else {
//                if(!isSettlementTime) {
//                    dialogProvider?.showProgressBar("Retrying....(count = $tryCount)") {
//                        onClose {
//                            dialogProvider.hideProgressBar()
//                            this@coroutineScope.cancel()
//                        }
//                    }
//                }
                safeRunIO(block = reFetcher)
            }
            tryCount++
            val response = result.data

            if (result.isFailure) {
                val error = result.error
                if (error.isTimeout() || error.isInternalServerError()) {
                    tryCount++
                    continue@transactionLoop
                }
                break@transactionLoop
            }

            if (response != null) {
                when {
                    response.isSuccessful == true -> {
                        break@transactionLoop
                    }
                    response.code != "00" -> {
                        break@transactionLoop
                    }
                }
            }
        }

        return@coroutineScope result
    }

suspend inline fun executeCheckTransactionStatus(
    crossinline fetcher: suspend () -> CardWithdrawalStatusResponse,
    crossinline reFetcher: suspend () -> CardWithdrawalStatusResponse,
    dialogProvider: DialogProvider?,
): SafeRunResult<CardWithdrawalStatusResponse> = coroutineScope {
    var result: SafeRunResult<CardWithdrawalStatusResponse> = SafeRunResult(Exception("Result not initialized"))
    var tryCount = 0
    val timeIncrement : Long = 5000
    var mutiplier = 1

    transactionLoop@ while (tryCount < 5) {
        result = if (tryCount == 0) {
            safeRunIO(block = fetcher)
        } else {
//            dialogProvider?.showProgressBar("Retrying check status...(count = $tryCount)") {
//                onClose {
//                    dialogProvider.hideProgressBar()
//                    this@coroutineScope.cancel()
//                }
//            }
            safeRunIO(block = reFetcher)
        }
        val response = result.data

        if (result.isFailure) {
            val error = result.error
            if (error.isTimeout() || error.isInternalServerError()) {
//                tryCount++
                continue@transactionLoop
            }
            break@transactionLoop
        }

        if (response != null && response.code != "68") {
            break@transactionLoop
        }
        tryCount++
        delay(timeIncrement*mutiplier)
        mutiplier++
    }
//    dialogProvider?.hideProgressBar()

    return@coroutineScope result
}
