package com.appzone.trident_s680

import android.content.Context
import android.graphics.BitmapFactory
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.pos.printer.Alignment
import com.cluster.pos.printer.ImageNode
import com.cluster.pos.printer.ImageNodeBitMap
import com.cluster.pos.printer.PosPrinter
import com.cluster.pos.printer.PrintJob
import com.cluster.pos.printer.PrintNode
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.TextNode
import com.cluster.pos.printer.WalkPaper
import com.cluster.pos.printer.printJob
import com.trendit.basesdk.POSDeviceManager
import com.trendit.basesdk.device.printer.OnPrintTaskListener
import com.trendit.basesdk.device.printer.PrinterConstants
import com.trendit.basesdk.device.printer.PrinterDevice
import com.trendit.basesdk.device.printer.format.BitmapFormat
import com.trendit.basesdk.device.printer.format.PrintAlign
import com.trendit.basesdk.device.printer.format.PrintFontSize
import com.trendit.basesdk.device.printer.format.TextFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
class TridentPrinter(override val context: Context, override val dialogProvider: DialogProvider) : PosPrinter {
    val printer: PrinterDevice = POSDeviceManager.getInstance().printerDevice
    private val mainScope = CoroutineScope(Dispatchers.Main)

    override fun check(): PrinterStatus {
        return translateStatus(printer.queryStatus())
    }
    override fun printAsync(
        nodes: List<PrintNode>,
        message: String,
        block: ((PrinterStatus) -> Unit)?
    ) {
        mainScope.launch {
            val status = print(printJob(nodes))
            block?.invoke(status)
        }
    }
    override suspend fun print(
        printJob: PrintJob,
        message: String,
        retryOnFail: Boolean
    ): PrinterStatus {
        for (node in printJob.nodes) when (node) {
            is TextNode -> printer.printText(node)
            is ImageNode -> printer.printImage(node)
            is ImageNodeBitMap -> printer.printImageBitmap(node)
            is WalkPaper -> printer.walkPaper(node.walkPaperAfterPrint)
        }
        return suspendCoroutine { continuation ->
            printer.startPrint(object : OnPrintTaskListener() {
                override fun onPrintResult(result: Int) {
                    if (result == PrinterConstants.TASK_STATUS_SUCCESS) {
                        continuation.resume(translateStatus(printer.queryStatus()))
                        printer.cutPaper()
                        printer.cancel()
                    } else {
                        continuation.resume(translateStatus(printer.queryStatus()))
                    }
                }
            })
        }
    }
    private fun translateStatus(code: Int): PrinterStatus = when (code) {
        0 -> PrinterStatus.READY
        1 -> PrinterStatus.BUSY
        3 -> PrinterStatus.OVER_HEAT
        2 -> PrinterStatus.NO_PAPER
        4 -> PrinterStatus.LOW_BATTERY
        else -> PrinterStatus.NOT_READY
    }

    private fun PrinterDevice.printImage(node : ImageNode){
        val bitmap = BitmapFactory.decodeResource(context.resources, node.drawable)
        printBitmap(BitmapFormat(), bitmap)
    }
    private fun PrinterDevice.printImageBitmap(nodeBitMap: ImageNodeBitMap) {
        printBitmap(BitmapFormat(), nodeBitMap.bitMap)
    }

    private fun PrinterDevice.printText(node: TextNode){
        val fontSize = when {
            node.wordFont > 30 -> PrintFontSize.FORMAT_FONT_SIZE_EXTRA_LARGE
            node.wordFont >= 20 -> PrintFontSize.FORMAT_FONT_SIZE_LARGE
            node.wordFont >= 15 -> PrintFontSize.FORMAT_FONT_SIZE_MEDIUM
            node.wordFont < 15 -> PrintFontSize.FORMAT_FONT_SIZE_SMALL
            else -> PrintFontSize.FORMAT_FONT_SIZE_EXTRA_SMALL
        }
        val format = TextFormat()
        format.align = node.align.toPrintAlign
        format.fontSize = fontSize
        format.isBold = node.isBold
        printText(format, node.text + "\n\n")
        walkPaper(node.walkPaperAfterPrint)
    }
    private fun PrinterDevice.walkPaper(distance : Int){
        if (distance > 0) {
            val format = TextFormat()
            format.align = PrintAlign.FORMAT_ALIGN_LEFT
            format.isBold = false
            format.fontSize = PrintFontSize.FORMAT_FONT_SIZE_EXTRA_LARGE
            printText(format, "\n".repeat(distance / 3))
        }
    }


    private inline val Alignment.toPrintAlign
        get() = when (this) {
            Alignment.LEFT -> PrintAlign.FORMAT_ALIGN_LEFT
            Alignment.RIGHT -> PrintAlign.FORMAT_ALIGN_RIGHT
            else -> PrintAlign.FORMAT_ALIGN_CENTER
        }
}