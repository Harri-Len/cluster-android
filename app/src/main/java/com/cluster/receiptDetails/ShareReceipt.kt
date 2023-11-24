package com.cluster.receiptDetails


import android.os.Environment
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.pdf.PdfWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


val TITLE_FONT = Font(Font.FontFamily.TIMES_ROMAN, 16f, Font.BOLD)
val BODY_FONT = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.NORMAL)

private fun createFile(): File {

    val title = "Receipt_${
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(
        Date()
    )}.pdf"
    val path = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    val file = File(path, title)
    if (!file.exists()) file.createNewFile()
    return file
}

private fun createDocument(): Document {

    val document = Document()
    document.setMargins(24f, 24f, 32f, 32f)
    document.pageSize = PageSize.A6
    return document
}

private fun setupPdfWriter(document: Document, file: File) {
    val pdf = PdfWriter.getInstance(document, FileOutputStream(file))
    pdf.setFullCompression()
    document.open()
}

fun createReceipt(
    title : String,
    receiptContent: String,
) : File {
    val file = createFile()
    val document = createDocument()

    setupPdfWriter(document, file)
    val firstPar = Paragraph(title, TITLE_FONT)
    firstPar.alignment = Element.ALIGN_CENTER
    val secPar = Paragraph(receiptContent, BODY_FONT)
    document.add(firstPar)
    document.add(secPar)

    document.close()

    return file
}

