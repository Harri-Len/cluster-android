package com.cluster.pos.printer

import android.graphics.Bitmap
import com.cluster.pos.R


@Suppress("FunctionName")
fun LogoNode(
    walkPaperAfterPrint: Int = 20,
    align: Alignment = Alignment.MIDDLE,
    printGray: Int = 5,
) = ImageNode(
    drawable = R.drawable.cc_printer_logo,
    walkPaperAfterPrint = walkPaperAfterPrint,
    align = align,
    printGray = printGray,
)

@Suppress("FunctionName")
fun LogoNodeBitmap(
    bitmap: Bitmap,
    walkPaperAfterPrint : Int = 20,
    align: Alignment = Alignment.MIDDLE,
    printGray: Int = 5
) = ImageNodeBitMap(
    bitMap = bitmap,
    walkPaperAfterPrint = walkPaperAfterPrint,
    align = align,
    printGray = printGray,
)

fun PrintJobScope.logo(
    walkPaperAfterPrint: Int = 20,
    align: Alignment = Alignment.MIDDLE,
    printGray: Int = 5,
) = image(
    drawable = R.drawable.cc_printer_logo,
    walkPaperAfterPrint = walkPaperAfterPrint,
    align = align,
    printGray = printGray,
)

fun PrintJobScope.goKollectLogo(
    walkPaperAfterPrint: Int = 20,
    align: Alignment = Alignment.MIDDLE,
    printGray: Int = 5,
) = image(
    drawable = R.drawable.cc_gokollect_printer_logo,
    walkPaperAfterPrint = walkPaperAfterPrint,
    align = align,
    printGray = printGray,
)

fun PrintJobScope.logoUrl(
    bitmap: Bitmap,
    walkPaperAfterPrint : Int = 20,
    align: Alignment = Alignment.MIDDLE,
    printGray: Int = 5
) = imageBitMap(
    bitmap = bitmap,
    walkPaperAfterPrint = walkPaperAfterPrint,
    align = align,
    printGray = printGray,
)