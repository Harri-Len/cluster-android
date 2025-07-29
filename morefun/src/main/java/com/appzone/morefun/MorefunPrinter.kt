package com.appzone.morefun

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.pos.printer.Alignment
import com.cluster.pos.printer.PosPrinter
import com.cluster.pos.printer.PrintJob
import com.cluster.pos.printer.PrintNode
import com.cluster.pos.printer.PrinterStatus
import com.cluster.pos.printer.TextNode
import com.morefun.yapi.ServiceResult
import com.morefun.yapi.device.printer.FontFamily
import com.morefun.yapi.device.printer.MulPrintStrEntity
import com.morefun.yapi.device.printer.OnPrintListener
import com.morefun.yapi.device.printer.Printer
import com.morefun.yapi.device.printer.PrinterConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

class MorefunPrinter(override val context: Context, override val dialogProvider: DialogProvider) : PosPrinter  {

    private val printerDevice = MorefunServiceProvider.deviceServiceEngine?.printer
    private val multipleAppPrinterDevice = MorefunServiceProvider.deviceServiceEngine?.multipleAppPrinter
    private val mainScope = CoroutineScope(Dispatchers.Main)
    override fun check(): PrinterStatus {
        var status = PrinterStatus.NOT_READY
        if(printerDevice != null){
            status = translateStatus(printerDevice.status)
        }
        return status
    }

    override fun printAsync(
        nodes: List<PrintNode>,
        message: String,
        block: ((PrinterStatus) -> Unit)?
    ) {
        TODO("Not yet implemented")
    }

    override suspend fun print(
        printJob: PrintJob,
        message: String,
        retryOnFail: Boolean
    ): PrinterStatus {
        TODO("Not yet implemented")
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

    private fun Printer.printText(node: TextNode) : List<Any>{
        val fontSize = when {
            node.wordFont > 30 -> FontFamily.BIG
            node.wordFont >= 20 -> FontFamily.MIDDLE
            node.wordFont >= 15 -> FontFamily.MIDDLE
            node.wordFont < 15 -> FontFamily.SMALL
            else -> FontFamily.SMALL
        }

        val config = Bundle()
        config.putInt(PrinterConfig.COMMON_GRAYLEVEL, PrinterConfig.PRINT_DENSITY_NORMAL)

        val list: MutableList<MulPrintStrEntity> = ArrayList()
        val entity = MulPrintStrEntity("", fontSize)
        entity.isBold = if(node.isBold) 1 else 0
        entity.fontsize = fontSize
        entity.gravity = node.align.toPrintAlign
        entity.marginX = 50
        entity.isUnderline = true
        entity.yspace = 30
        list.add(entity)
        list.add(MulPrintStrEntity(node.text + "\n\n", fontSize))
//        multipleAppPrinterDevice?.printStr(list, object : OnPrintListener.Stub() {
//            override fun onPrintResult(p0: Int) {
//                TODO("Not yet implemented")
//            }
//
//        }, config)
//        walkPaper(node.walkPaperAfterPrint)

        return listOf(config, list)
    }


    private inline val Alignment.toPrintAlign
        get() = when (this) {
            Alignment.LEFT -> Gravity.START
            Alignment.RIGHT -> Gravity.END
            else -> Gravity.CENTER
        }
}