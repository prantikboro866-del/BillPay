package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.StoreProfileEntity
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder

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
        val grandLabelPaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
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

        canvas.drawText("GRAND TOTAL", left, y, grandLabelPaint)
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

    /**
     * Generates a high-resolution PNG bill receipt image suitable for WhatsApp Picture sharing,
     * optionally embedding the store's UPI QR code at the bottom.
     */
    fun generateInvoiceImage(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>,
        upiUriForQr: String? = null
    ): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "${bill.invoiceNumber}.png")

        val qrBitmap = upiUriForQr?.takeIf { it.isNotBlank() }?.let { MoneyUtils.generateQrBitmap(it, 260) }
        val width = 760
        val extraQrHeight = if (qrBitmap != null) 310 else 0
        val height = (620 + items.size * 44 + extraQrHeight).coerceAtLeast(760)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Indigo top header + Amber accent line
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(49, 46, 129) }
        canvas.drawRect(0f, 0f, width.toFloat(), 156f, headerPaint)
        val amberLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 158, 11) }
        canvas.drawRect(0f, 156f, width.toFloat(), 166f, amberLine)

        val cx = width / 2f
        val storePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(store?.storeName?.ifBlank { "BillPay Store" } ?: "BillPay Store", cx, 64f, storePaint)

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(224, 231, 255)
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        val headerSub = listOfNotNull(
            store?.phone?.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            store?.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
        ).joinToString("  •  ").ifBlank { "Tax Invoice Receipt" }
        canvas.drawText(headerSub, cx, 108f, subHeaderPaint)

        val left = 42f
        val right = width - 42f
        var y = 212f

        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 21, 42)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(78, 84, 117)
            textSize = 20f
        }
        val rightBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 21, 42)
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(226, 230, 245)
            strokeWidth = 2f
        }

        canvas.drawText("Invoice: ${bill.invoiceNumber}", left, y, boldPaint)
        canvas.drawText(MoneyUtils.formatDateOnly(bill.billedAtEpochMs), right, y, rightBodyPaint)
        y += 32f
        if (!bill.customerName.isNullOrBlank()) {
            canvas.drawText("Customer: ${bill.customerName}", left, y, bodyPaint)
            y += 30f
        }

        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 30f

        canvas.drawText("Item", left, y, boldPaint)
        canvas.drawText("Qty", left + 380f, y, boldPaint)
        canvas.drawText("Amount", right, y, Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 16f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 32f

        for (item in items) {
            val label = if (item.productName.length > 24) item.productName.take(23) + "…" else item.productName
            canvas.drawText(label, left, y, Paint(bodyPaint).apply { color = Color.rgb(19, 21, 42) })
            canvas.drawText("${item.quantity} ${item.unit}", left + 380f, y, bodyPaint)
            canvas.drawText(MoneyUtils.formatPaise(item.lineTotalPaise, true), right, y, rightBodyPaint)
            y += 38f
        }

        y += 6f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 34f

        canvas.drawText("Subtotal (GST Incl.)", left, y, bodyPaint)
        canvas.drawText(MoneyUtils.formatPaise(bill.subtotalPaise, true), right, y, rightBodyPaint)
        y += 30f

        if (bill.discountPaise > 0L) {
            canvas.drawText("Discount", left, y, bodyPaint)
            canvas.drawText("-${MoneyUtils.formatPaise(bill.discountPaise, true)}", right, y, rightBodyPaint)
            y += 30f
        }

        canvas.drawText("GST Included (CGST + SGST)", left, y, bodyPaint)
        canvas.drawText(MoneyUtils.formatPaise(bill.totalTaxPaise, true), right, y, rightBodyPaint)
        y += 22f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 40f

        val totalAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(49, 46, 129)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("GRAND TOTAL", left, y, Paint(boldPaint).apply { textSize = 26f })
        canvas.drawText(MoneyUtils.formatPaise(bill.grandTotalPaise, true), right, y, totalAmountPaint)
        y += 36f

        val paymentParts = buildList {
            if (bill.cashPaise > 0L) add("Cash ${MoneyUtils.formatPaise(bill.cashPaise)}")
            if (bill.upiPaise > 0L) add("UPI ${MoneyUtils.formatPaise(bill.upiPaise)}")
            if (bill.cardPaise > 0L) add("Card ${MoneyUtils.formatPaise(bill.cardPaise)}")
            if (bill.udharPaise > 0L) add("Udhar ${MoneyUtils.formatPaise(bill.udharPaise)}")
        }.joinToString(" • ")
        if (paymentParts.isNotBlank()) {
            canvas.drawText("Payment: $paymentParts", left, y, bodyPaint)
            y += 34f
        }

        if (qrBitmap != null) {
            y += 8f
            val qrSize = 210
            val qrLeft = cx - qrSize / 2f
            val qrBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(49, 46, 129)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(
                RectF(qrLeft - 12f, y - 12f, qrLeft + qrSize + 12f, y + qrSize + 12f),
                16f,
                16f,
                qrBoxPaint
            )
            canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, y, qrLeft + qrSize, y + qrSize), null)
            y += qrSize + 36f
            canvas.drawText(
                "Scan to Pay via UPI (${store?.upiId?.trim().orEmpty()})",
                cx,
                y,
                Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
            )
            y += 28f
        }

        canvas.drawText(
            "Thank you! • Powered by BillPay",
            cx,
            (height - 26f).coerceAtLeast(y + 18f),
            Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
        )

        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    fun normalizeWhatsAppDigits(rawPhone: String?): String? {
        val digits = rawPhone.orEmpty().filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            digits.length >= 11 -> digits
            else -> null
        }
    }

    private fun resolveInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    fun buildWhatsAppBillSummary(
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>,
        upiUri: String? = null
    ): String = buildString {
        append("*${store?.storeName?.ifBlank { "BillPay Store" } ?: "BillPay Store"}*\n")
        append("Invoice: ${bill.invoiceNumber}\n")
        append("Date: ${MoneyUtils.formatDateTime(bill.billedAtEpochMs)}\n")
        if (!bill.customerName.isNullOrBlank()) {
            append("Customer: ${bill.customerName}\n")
        }
        append("\n*Items:*\n")
        items.forEach { item ->
            append("• ${item.productName} × ${item.quantity} ${item.unit} = ${MoneyUtils.formatPaise(item.lineTotalPaise, true)}\n")
        }
        if (bill.discountPaise > 0L) {
            append("Discount: -${MoneyUtils.formatPaise(bill.discountPaise, true)}\n")
        }
        append("GST Included: ${MoneyUtils.formatPaise(bill.totalTaxPaise, true)}\n")
        append("*Total: ${MoneyUtils.formatPaise(bill.grandTotalPaise, true)}*\n")
        if (bill.udharPaise > 0L) {
            append("Udhar Credit: ${MoneyUtils.formatPaise(bill.udharPaise, true)}\n")
        }
        if (!upiUri.isNullOrBlank()) {
            append("\nPay via UPI (${store?.upiId?.trim().orEmpty()}):\n$upiUri\n")
        }
        append("\nThank you for shopping with us!")
    }

    fun shareInvoicePdf(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>
    ) {
        shareInvoiceViaWhatsApp(
            context = context,
            store = store,
            bill = bill,
            items = items,
            sendAsPicture = false,
            customerPhone = null,
            upiUriForQr = null,
            forceChooser = true
        )
    }

    fun shareInvoiceViaWhatsApp(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>,
        sendAsPicture: Boolean,
        customerPhone: String?,
        upiUriForQr: String?,
        forceChooser: Boolean = false
    ) {
        val attachmentFile = if (sendAsPicture) {
            generateInvoiceImage(context, store, bill, items, upiUriForQr)
        } else {
            generateInvoicePdf(context, store, bill, items)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            attachmentFile
        )
        val summaryText = buildWhatsAppBillSummary(store, bill, items, upiUriForQr)
        val mime = if (sendAsPicture) "image/png" else "application/pdf"

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${bill.invoiceNumber}")
            putExtra(Intent.EXTRA_TEXT, summaryText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val waPkg = if (!forceChooser) resolveInstalledWhatsAppPackage(context) else null
        val waDigits = normalizeWhatsAppDigits(customerPhone)
        if (waPkg != null) {
            baseIntent.setPackage(waPkg)
            if (waDigits != null) {
                baseIntent.putExtra("jid", "$waDigits@s.whatsapp.net")
            }
        }

        try {
            if (waPkg != null) {
                context.startActivity(baseIntent)
            } else {
                context.startActivity(
                    Intent.createChooser(
                        baseIntent,
                        if (sendAsPicture) "Share Bill Picture" else "Share Invoice PDF"
                    )
                )
            }
        } catch (_: ActivityNotFoundException) {
            // Fallback to generic chooser if direct WhatsApp package failed
            baseIntent.setPackage(null)
            try {
                context.startActivity(Intent.createChooser(baseIntent, "Share Invoice"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "No app available to share invoice", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openWhatsAppOrderMessage(
        context: Context,
        store: StoreProfileEntity?,
        bill: BillEntity,
        items: List<BillItemEntity>,
        customerPhone: String?,
        upiUriForQr: String?
    ) {
        val storeName = store?.storeName?.ifBlank { "BillPay Store" } ?: "BillPay Store"
        val message = buildString {
            append("*Order Confirmation - $storeName*\n")
            append("Invoice: ${bill.invoiceNumber}\n")
            if (!bill.customerName.isNullOrBlank()) {
                append("Customer: ${bill.customerName}\n")
            }
            append("\n*Items (${items.sumOf { it.quantity }}):*\n")
            items.forEach { item ->
                append("• ${item.productName} × ${item.quantity} ${item.unit} — ${MoneyUtils.formatPaise(item.lineTotalPaise, true)}\n")
            }
            append("\n*Total: ${MoneyUtils.formatPaise(bill.grandTotalPaise, true)}*\n")
            if (bill.udharPaise > 0L) {
                append("Pending Udhar: ${MoneyUtils.formatPaise(bill.udharPaise, true)}\n")
            }
            if (!upiUriForQr.isNullOrBlank()) {
                append("\nPay via UPI (${store?.upiId?.trim().orEmpty()}):\n$upiUriForQr\n")
            }
            append("\nYour order is packed and ready. Thank you!")
        }

        val waDigits = normalizeWhatsAppDigits(customerPhone)
        if (waDigits != null) {
            val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
            val waUrl = "https://wa.me/$waDigits?text=$encoded"
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
                return
            } catch (_: ActivityNotFoundException) {
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val waPkg = resolveInstalledWhatsAppPackage(context)
        if (waPkg != null) {
            sendIntent.setPackage(waPkg)
        }
        try {
            if (waPkg != null) {
                context.startActivity(sendIntent)
            } else {
                context.startActivity(Intent.createChooser(sendIntent, "Send Order on WhatsApp"))
            }
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "WhatsApp or messaging app not found", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareUpiQrBitmap(
        context: Context,
        qrBitmap: Bitmap,
        storeName: String,
        vpa: String,
        amountPaise: Long,
        invoiceNumber: String,
        upiUri: String
    ) {
        val width = 840
        val height = 1040
        val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.WHITE })
        canvas.drawRect(0f, 0f, width.toFloat(), 200f, Paint().apply { color = Color.rgb(49, 46, 129) })
        canvas.drawRect(0f, 200f, width.toFloat(), 210f, Paint().apply { color = Color.rgb(245, 158, 11) })

        val cx = width / 2f
        canvas.drawText(
            storeName.ifBlank { "BillPay Store" },
            cx,
            88f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 40f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            MoneyUtils.formatPaise(amountPaise, showZeroDecimals = amountPaise % 100L != 0L),
            cx,
            158f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 158, 11)
                textSize = 48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )

        val qrSize = 520
        val qrLeft = (width - qrSize) / 2f
        val qrTop = 264f
        canvas.drawRoundRect(
            RectF(qrLeft - 20f, qrTop - 20f, qrLeft + qrSize + 20f, qrTop + qrSize + 20f),
            24f,
            24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(49, 46, 129)
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
        )
        canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)

        canvas.drawText(
            vpa,
            cx,
            866f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(19, 21, 42)
                textSize = 32f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            "Bill $invoiceNumber • GPay, PhonePe, Paytm, BHIM",
            cx,
            936f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(78, 84, 117)
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
        )

        val qrDir = File(context.cacheDir, "upi_qr").apply { mkdirs() }
        val outFile = File(qrDir, "bill_${invoiceNumber}_qr.png")
        FileOutputStream(outFile).use { stream ->
            card.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "Pay ${MoneyUtils.formatPaise(amountPaise, true)} to $storeName ($vpa) for Bill $invoiceNumber\n$upiUri"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share Payment UPI QR"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app available to share QR", Toast.LENGTH_SHORT).show()
        }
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
        try {
            context.startActivity(Intent.createChooser(intent, "Send Udhar Reminder"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No messaging app found to share reminder", Toast.LENGTH_SHORT).show()
        }
    }
}
