package com.cluster.receiptDetails


import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import com.cluster.BuildConfig
import com.cluster.R
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.Image
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Rectangle
import com.itextpdf.text.pdf.PdfWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/***
 *Created by Abednego Aginam (aaginam@qore.inc) 2023
 */

val TITLE_FONT = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD)
val BODY_FONT = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL)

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
    val receiptWidth = 250f
    val receiptHeight = 380f

    val customPageSize = Rectangle(receiptWidth, receiptHeight)
    val document = Document()
    document.setMargins(24f, 24f, 32f, 32f)
    document.pageSize = customPageSize
    return document
}

private fun setupPdfWriter(document: Document, file: File) {
    val pdf = PdfWriter.getInstance(document, FileOutputStream(file))
    pdf.setFullCompression()
    document.open()
}

fun receiptTranStatus(
    reason: String? = null,
) : String {
    return """
       $reason
    """.trimIndent()
}

fun receiptFooter(context: Context) : String {
    return  """
    -----------------------------
    ${context.getString(R.string.app_name)} v${BuildConfig.VERSION_NAME}. Powered by ${context.getString(R.string.institution_name)}
    ${context.getString(R.string.institution_website)}
        """.trimIndent()

}

fun createReceipt(
    title : String,
    receiptContent: String,
    institutionName : String,
    institutionLogo: Bitmap,
    transactionStatus : String,
    footer : String
) : File {
    val file = createFile()
    val document = createDocument()

    setupPdfWriter(document, file)

    val byteArrayOutputStream = ByteArrayOutputStream()
    institutionLogo.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
    val imageBytes: ByteArray = byteArrayOutputStream.toByteArray()

    val image = Image.getInstance(imageBytes).apply {
        scaleToFit(80f, 80f)
        alignment = Element.ALIGN_CENTER
    }

    val titleParagraph = Paragraph(title, TITLE_FONT).apply {
        alignment = Element.ALIGN_CENTER
    }

    val institutionNameParagraph = Paragraph(institutionName, TITLE_FONT).apply {
        alignment = Element.ALIGN_CENTER
    }

    val contentParagraph = Paragraph(receiptContent, BODY_FONT)

    val transactionStatusParagraph = Paragraph(transactionStatus, BODY_FONT)
    val footerParagraph = Paragraph(footer, BODY_FONT)

    document.add(image)
    document.add(institutionNameParagraph)
    document.add(titleParagraph)
    document.add(contentParagraph)
    document.add(transactionStatusParagraph)
    document.add(footerParagraph)



    document.close()

    return file
}

