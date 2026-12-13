package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.StoreProfileEntity
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object InvoicePdfAndPrint {

    fun generateInvoicePdf(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>
    ): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "${bill.invoiceNumber}.pdf")

        val pageWidth = 420 // A5-like clean thermal/compact invoice width in points
        val lineCountEstimate = items.size + 22
        val pageHeight = (420 + lineCountEstimate * 18).coerceAtLeast(595)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(49, 46, 129) // Indigo
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10f
        }
        val rightBodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint().apply {
            color = Color.rgb(49, 46, 129)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        val cx = pageWidth / 2f
        val left = 24f
        val right = pageWidth - 24f
        var y = 36f

        canvas.drawText(store?.storeName?.ifBlank { "BillPay Store" } ?: "BillPay Store", cx, y, titlePaint)
        y += 16f
        if (!store?.address.isNullOrBlank()) {
            val centerSmall = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(store!!.address.take(55), cx, y, centerSmall)
            y += 13f
        }
        val contactLine = listOfNotNull(
            store?.phone?.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            store?.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
        ).joinToString("  |  ")
        if (contactLine.isNotBlank()) {
            val centerSmall = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(contactLine, cx, y, centerSmall)
            y += 14f
        }

        y += 4f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        canvas.drawText("TAX INVOICE", left, y, boldPaint)
        canvas.drawText(bill.invoiceNumber, right, y, rightBodyPaint)
        y += 14f
        canvas.drawText("Date: ${MoneyUtils.formatDateTime(bill.billedAtEpochMs)}", left, y, bodyPaint)
        if (!bill.customerName.isNullOrBlank()) {
            canvas.drawText("Customer: ${bill.customerName}", right, y, rightBodyPaint)
        }
        y += 12f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        // Table Header
        canvas.drawText("Item", left, y, boldPaint)
        canvas.drawText("Qty", left + 185f, y, boldPaint)
        canvas.drawText("GST", left + 235f, y, boldPaint)
        canvas.drawText("Amount", right, y, Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 8f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 14f

        for (item in items) {
            val itemName = if (item.productName.length > 26) item.productName.take(25) + "…" else item.productName
            canvas.drawText(itemName, left, y, bodyPaint)
            canvas.drawText("${item.quantity} ${item.unit}", left + 185f, y, bodyPaint)
            canvas.drawText("${item.gstRatePercent}%", left + 235f, y, bodyPaint)
            canvas.drawText(MoneyUtils.formatPaise(item.lineTotalPaise, showZeroDecimals = true), right, y, rightBodyPaint)
            y += 16f
        }

        y += 4f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        canvas.drawText("Subtotal (GST Incl.)", left, y, bodyPaint)
        canvas.drawText(MoneyUtils.formatPaise(bill.subtotalPaise, true), right, y, rightBodyPaint)
        y += 14f

        if (bill.discountPaise > 0L) {
            canvas.drawText("Discount", left, y, bodyPaint)
            canvas.drawText("-${MoneyUtils.formatPaise(bill.discountPaise, true)}", right, y, rightBodyPaint)
            y += 14f
        }

        canvas.drawText("Taxable Value", left, y, bodyPaint)
        canvas.drawText(MoneyUtils.formatPaise(bill.taxablePaise, true), right, y, rightBodyPaint)
        y += 14f

        canvas.drawText("CGST", left, y, bodyPaint)
        canvas.drawText(MoneyUtils.formatPaise(bill.cgstPaise, true), right, y, rightBodyPaint)
        y += 14f

        canvas.drawText("SGST", left, y, bodyPaint)
        canvas.drawText(MoneyUtils.formatPaise(bill.sgstPaise, true), right, y, rightBodyPaint)
        y += 10f

        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 18f

        canvas.drawText("GRAND TOTAL", left, y, boldPaint.apply { textSize = 13f })
        canvas.drawText(MoneyUtils.formatPaise(bill.grandTotalPaise, true), right, y, rightBoldPaint)
        y += 18f

        val paymentParts = buildList {
            if (bill.cashPaise > 0L) add("Cash: ${MoneyUtils.formatPaise(bill.cashPaise)}")
            if (bill.upiPaise > 0L) add("UPI: ${MoneyUtils.formatPaise(bill.upiPaise)}")
            if (bill.cardPaise > 0L) add("Card: ${MoneyUtils.formatPaise(bill.cardPaise)}")
            if (bill.udharPaise > 0L) add("Udhar: ${MoneyUtils.formatPaise(bill.udharPaise)}")
        }.joinToString("  |  ")
        if (paymentParts.isNotBlank()) {
            canvas.drawText("Paid via: $paymentParts", left, y, bodyPaint)
            y += 14f
        }
        if (bill.changeReturnedPaise > 0L) {
            canvas.drawText("Change Returned: ${MoneyUtils.formatPaise(bill.changeReturnedPaise)}", left, y, bodyPaint)
            y += 14f
        }

        y += 16f
        val footerPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("Thank you for shopping with us! • Powered by BillPay", cx, y, footerPaint)

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        return file
    }

    fun shareInvoicePdf(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>
    ) {
        val pdfFile = generateInvoicePdf(context, store, bill, items)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val summaryText = buildString {
            append("${store?.storeName ?: "BillPay Store"}\n")
            append("Invoice: ${bill.invoiceNumber}\n")
            append("Total: ${MoneyUtils.formatPaise(bill.grandTotalPaise, true)} (GST Incl.)\n")
            append("Thank you!")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${bill.invoiceNumber}")
            putExtra(Intent.EXTRA_TEXT, summaryText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Invoice PDF"))
    }

    fun printInvoicePdf(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>
    ) {
        val pdfFile = generateInvoicePdf(context, store, bill, items)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${bill.invoiceNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("BillPay_${bill.invoiceNumber}", adapter, null)
    }

    fun shareUdharReminder(
        context: Context,
        storeName: String,
        customerName: String,
        balancePaise: Long
    ) {
        val message = "Namaste $customerName ji,\n" +
            "Friendly reminder from $storeName: Your pending Udhar balance is ${MoneyUtils.formatPaise(balancePaise, true)}.\n" +
            "Thank you!"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, "Send Udhar Reminder"))
    }
}
