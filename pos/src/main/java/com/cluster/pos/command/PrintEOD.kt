package com.cluster.pos.command

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.JSON_STORAGE
import com.cluster.core.data.prefs.LocalStorage.Companion.USER_TYPE
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.delegates.retrieveHashMap
import com.cluster.core.util.delegates.toUserTypeName
import com.cluster.core.util.format
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.Platform
import com.cluster.pos.PosActivity
import com.cluster.pos.R
import com.cluster.pos.extension.isSuccessful
import com.cluster.pos.extension.retrievalReferenceNumber37
import com.cluster.pos.extension.transactionAmount4
import com.cluster.pos.helpers.EODReportStatusCodeConverter
import com.cluster.pos.models.FinancialTransaction
import com.cluster.pos.printer.Alignment
import com.cluster.pos.printer.ParcelablePrintJob
import com.cluster.pos.printer.PosPrinter
import com.cluster.pos.printer.PrintJob
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.printJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 6/26/2019.
 * Appzone Ltd
 *
 *
 * EOD Report Format
 * -----------
 * 1. Time of Transaction
 * 2. Type of Transaction
 * 3. PAN
 * 4. Amount
 * 5. Status (Approved or Declined)
 * -----------
 * 6. Total Card Transactions for the day
 * 7. Total Cash Transaction for the day
 *
 */

private const val BATCH_SIZE = 20
suspend fun printEOD(
    dialogProvider: DialogProvider,
    localDate: LocalDate,
    printer: PosPrinter,
    activity: PosActivity
) {
    val preferences by lazy{ activity.getSharedPreferences(JSON_STORAGE, 0) }
    val transactions = withContext(Dispatchers.IO) {
        val zoneOffset = ZoneOffset.of("+0100")
        val from: Instant = localDate.atStartOfDay().toInstant(zoneOffset)
        val to: Instant = localDate.plusDays(1).atStartOfDay().toInstant(zoneOffset)
            activity.posDatabase
            .financialTransactionDao()
            .findAllInRange(from = from, to = to)
    }
    if (transactions.isEmpty()) {
        dialogProvider.showError("No Transactions")
        return
    }

    if(transactions.size > 20){
        dialogProvider.confirm(title = "Confirm", "There are ${transactions.size} transactions. The printing would be done in batches of 20. Do you want to continue ?"){
           onSubmit {
               if(it) {
                   activity.mainScope.launch {
                       printBatchTransactions(preferences, transactions,localDate,printer,dialogProvider)
                   }
               }
           }
        }
    }
    else {
        val receipt = eodReceipt(sharedPreferences = preferences, localDate = localDate, transactions = transactions)
        printReceipt(printer, dialogProvider, receipt)
    }

}

fun eodReceipt(
    sharedPreferences: SharedPreferences,
    localDate: LocalDate,
    transactions : List<FinancialTransaction>
) = printJob {

    val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = sharedPreferences, prefKey = USER_TYPE)

    var totalAmount = 0.0

    text(
        text = "END OF DAY RECEIPT $localDate",
        fontSize = 25,
    )
    text(
        text = "\n-------------------------------\n"
    )
    for (trn in transactions) {
        var transactionType = trn.type
        val iso = trn.isoMsg
        val transactionAmount = iso.transactionAmount4?.toDoubleOrNull()?.div(100.0) ?: 0.0
        if (iso.isSuccessful) {
            totalAmount += transactionAmount
        }

        if(transactionType == "PURCHASE") {
            if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
                val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
                transactionType = userType.toUserTypeName()
            }
        }

        text( """
              Time    ${trn.createdAt.format("dd/MM/yyyy hh:mm a", "+0100")}
              Type    $transactionType
              PAN     ${trn.pan}
              Amount  ${transactionAmount.toCurrencyFormat()}
              RRN     ${trn.isoMsg.retrievalReferenceNumber37}
              Status  ${if (iso.isSuccessful) "APPROVED" else if (trn.transmissionErrorResponse.isNotEmpty()) EODReportStatusCodeConverter[trn.transmissionErrorResponse] ?: "PENDING" else "DECLINED"}
              ------------------ 
              """.trimIndent(), align = Alignment.LEFT,
            fontSize = 20
        )
    }
    text(
        """
            ${totalAmount.toCurrencyFormat()} in successful card transactions
            Total Card Transactions ${transactions.size}
        """.trimIndent(),  align = Alignment.LEFT,
        fontSize = 20
    )
   walkPaper(20)

}

suspend fun showDialog(dialogProvider: DialogProvider){
    dialogProvider.showProgressBar("Connecting to host")
    delay(2000)
    dialogProvider.showProgressBar("Receiving reply")
    delay(2000)
    dialogProvider.showSuccess("Batch reconciled")
}

suspend fun printReceipt(
    printer: PosPrinter,
    dialogProvider: DialogProvider,
    receipt : PrintJob
){
    if(Platform.deviceType in setOf(7,9)){
        val printerStatus = printer.check()
        if(printerStatus != PrinterStatus.READY){
            dialogProvider.showError(printerStatus.message)
            return
        }
        showDialog(dialogProvider)
        printer.printAsync(printJob = receipt)
    } else {
        showDialog(dialogProvider)
        printer.printAsync(receipt) { printerStatus ->
            if (printerStatus != PrinterStatus.READY) dialogProvider.showError(printerStatus.message)
        }
    }
}

suspend fun printBatchTransactions(
    sharedPreferences: SharedPreferences,
    transactions : List<FinancialTransaction>,
    localDate: LocalDate,
    printer: PosPrinter,
    dialogProvider: DialogProvider,
) {
    val numBatches = (transactions.size + BATCH_SIZE - 1) / BATCH_SIZE
    var batchReceipt: ParcelablePrintJob?
    for (i in 0 until numBatches) {
        val start = i * BATCH_SIZE
        val end = minOf(start + BATCH_SIZE, transactions.size)
        val batchTransactions = transactions.subList(start, end)
        batchReceipt = eodReceipt(sharedPreferences = sharedPreferences, localDate = localDate, transactions = batchTransactions)
        delay(5000L)
        printReceipt(printer, dialogProvider, batchReceipt)
        delay(32000L)
    }
}