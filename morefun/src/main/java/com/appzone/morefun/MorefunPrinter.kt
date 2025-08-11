package com.appzone.morefun

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.view.Gravity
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
import com.morefun.yapi.ServiceResult
import com.morefun.yapi.device.printer.FontFamily
import com.morefun.yapi.device.printer.OnPrintListener
import com.morefun.yapi.device.printer.Printer
import com.morefun.yapi.device.printer.PrinterConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class MorefunPrinter(override val context: Context, override val dialogProvider: DialogProvider) : PosPrinter  {

    private val printer = MorefunServiceProvider.deviceServiceEngine?.printer
    private val mainScope = CoroutineScope(Dispatchers.Main)

    init {
        printer?.initPrinter()
    }
    override fun check(): PrinterStatus {
        var status = PrinterStatus.NOT_READY
        if(printer != null){
            status = translateStatus(printer.status)
        }
        return status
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
        val config = Bundle()
        config.putInt(PrinterConfig.COMMON_GRAYLEVEL, PrinterConfig.PRINT_DENSITY_NORMAL)
        config.putInt(PrinterConfig.COMMON_TYPEFACE, Typeface.NORMAL)
        printer?.setConfig(config)
        for (node in printJob.nodes) when (node) {
            is TextNode -> printer?.printText(node)
            is ImageNode -> printer?.printImage(node)
            is ImageNodeBitMap -> printer?.printImageBitmap(node)
            is WalkPaper -> printer?.walkPaper(node.walkPaperAfterPrint)
        }
        return suspendCoroutine { continuation ->
            printer?.startPrint(object :  OnPrintListener{
                override fun asBinder(): IBinder {
                    return Binder()
                }

                override fun onPrintResult(p0: Int) {
                    if(p0 == ServiceResult.Success){
                        continuation.resume(translateStatus(printer.status))
                        printer.cutPaper()
                    }
                    else{
                        continuation.resume(translateStatus(printer.status))
                    }
                }

            })
        }
    }

    private fun translateStatus(code: Int): PrinterStatus = when (code) {
        ServiceResult.Success ->  PrinterStatus.READY
        ServiceResult.Printer_Print_Fail -> PrinterStatus.NO_COMMUNICATION
        ServiceResult.Printer_Busy -> PrinterStatus.BUSY
        ServiceResult.Printer_PaperLack -> PrinterStatus.NO_PAPER
        ServiceResult.Printer_AddImg_Fail -> PrinterStatus.IMAGE_NOT_FOUND
        ServiceResult.Printer_Low_Power -> PrinterStatus.LOW_BATTERY
        ServiceResult.Printre_TooHot -> PrinterStatus.OVER_HEAT
        else -> PrinterStatus.NOT_READY
    }

    private fun Printer.printImage(node : ImageNode) {
        val bitmap = BitmapFactory.decodeResource(context.resources, node.drawable)
        appendImage(bitmap)
    }

    private fun Printer.printImageBitmap(nodeBitMap: ImageNodeBitMap) {
        appendImage(nodeBitMap.bitMap)
    }

    private fun Printer.printText(node: TextNode) {
        val fontSize = when {
            node.wordFont > 30 -> FontFamily.BIG
            node.wordFont >= 20 -> FontFamily.MIDDLE
            node.wordFont >= 15 -> FontFamily.MIDDLE
            node.wordFont < 15 -> FontFamily.SMALL
            else -> FontFamily.SMALL
        }
        appendPrnStr(if (node.align == Alignment.LEFT) node.text else node.text.printAlignCenter(), fontSize, node.isBold)
        walkPaper(node.walkPaperAfterPrint)
    }

    private fun Printer.walkPaper(distance: Int) {
        if (distance > 0) {
            appendPrnStr("\n".repeat(distance / 3), FontFamily.MIDDLE, false)
        }
    }

    private fun String.printAlignCenter(paperWidth : Int = 42) : String{
        val clean = this.trim()
        if (clean.length >= paperWidth) return clean
        val padding = paperWidth - clean.length
        val padStart = padding / 2
        val padEnd = padding - padStart
        return " ".repeat(padStart) + clean + " ".repeat(padEnd)
    }

}