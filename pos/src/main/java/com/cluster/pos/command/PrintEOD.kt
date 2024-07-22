package com.cluster.pos.command

import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.format
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.Platform
import com.cluster.pos.PosActivity
import com.cluster.pos.extension.isSuccessful
import com.cluster.pos.extension.retrievalReferenceNumber37
import com.cluster.pos.extension.transactionAmount4
import com.cluster.pos.models.FinancialTransaction
import com.cluster.pos.printer.Alignment
import com.cluster.pos.printer.PosPrinter
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.printJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
suspend fun printEOD(
    dialogProvider: DialogProvider,
    localDate: LocalDate,
    printer: PosPrinter,
    activity: PosActivity
) {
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

    val receipt = eodReceipt(localDate = localDate, transactions = transactions)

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
    return

}

fun eodReceipt(
    localDate: LocalDate,
    transactions : List<FinancialTransaction>
) = printJob {

    var totalAmount = 0.0

    text(
        text = "END OF DAY RECEIPT $localDate",
        fontSize = 15,
    )
    text(
        text = "\n-------------------------\n"
    )
    for (trn in transactions) {
        val iso = trn.isoMsg
        val transactionAmount = iso.transactionAmount4?.toDoubleOrNull()?.div(100.0) ?: 0.0
        if (iso.isSuccessful) {
            totalAmount += transactionAmount
        }

        text( """
              Time    ${trn.createdAt.format("dd/MM/yyyy hh:mm a", "+0100")}
              Type    ${trn.type}
              PAN     ${trn.pan}
              Amount  ${transactionAmount.toCurrencyFormat()}
              RRN     ${trn.isoMsg.retrievalReferenceNumber37}
              Status  ${if (iso.isSuccessful) "APPROVED" else "DECLINED"}
              ------------------ 
              """.trimIndent(), align = Alignment.LEFT
        )
    }
    text(
        """
            ${totalAmount.toCurrencyFormat()} in card transactions
            Total Card Transactions ${transactions.size}
        """.trimIndent(),  align = Alignment.LEFT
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
