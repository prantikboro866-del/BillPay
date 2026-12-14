package com.example.util

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLEncoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object MoneyUtils {

    private val indiaLocale = Locale("en", "IN")

    /**
     * Formats integer paise to Indian Rupee currency string (e.g., ₹1,250 or ₹1,250.50).
     */
    fun formatPaise(paise: Long, showZeroDecimals: Boolean = false): String {
        val isNegative = paise < 0
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100
        val remPaise = absPaise % 100
        val intFormatter = NumberFormat.getNumberInstance(indiaLocale)
        val formattedRupees = intFormatter.format(rupees)
        val prefix = if (isNegative) "-₹" else "₹"
        return if (remPaise == 0L && !showZeroDecimals) {
            "$prefix$formattedRupees"
        } else {
            val paiseStr = remPaise.toString().padStart(2, '0')
            "$prefix$formattedRupees.$paiseStr"
        }
    }

    /**
     * Formats integer paise to plain decimal string for UPI amount parameter (e.g., "125.50").
     */
    fun paiseToDecimalString(paise: Long): String {
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100
        val rem = absPaise % 100
        return "$rupees.${rem.toString().padStart(2, '0')}"
    }

    /**
     * Parses a user-entered rupee string (like "149.50" or "200") into integer paise.
     * Returns null if invalid or negative.
     */
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed < 0.0) return null
        return (parsed * 100.0).roundToLong()
    }

    data class GstSplit(
        val inclusiveTotalPaise: Long,
        val taxablePaise: Long,
        val totalTaxPaise: Long,
        val cgstPaise: Long,
        val sgstPaise: Long
    )

    /**
     * Prices include GST:
     * tax = price * rate / (100 + rate), rounded half-up to nearest integer paisa.
     * Split into CGST and SGST for intra-state supply (cgst + sgst == totalTaxPaise).
     */
    fun calculateInclusiveGst(inclusivePricePaise: Long, gstRatePercent: Int): GstSplit {
        if (inclusivePricePaise <= 0L || gstRatePercent <= 0) {
            return GstSplit(
                inclusiveTotalPaise = inclusivePricePaise.coerceAtLeast(0L),
                taxablePaise = inclusivePricePaise.coerceAtLeast(0L),
                totalTaxPaise = 0L,
                cgstPaise = 0L,
                sgstPaise = 0L
            )
        }
        val numerator = inclusivePricePaise * gstRatePercent.toLong()
        val denominator = 100L + gstRatePercent.toLong()
        // Half-up integer division in paise
        val totalTax = (numerator + (denominator / 2L)) / denominator
        val taxable = (inclusivePricePaise - totalTax).coerceAtLeast(0L)
        val cgst = totalTax / 2L
        val sgst = totalTax - cgst
        return GstSplit(
            inclusiveTotalPaise = inclusivePricePaise,
            taxablePaise = taxable,
            totalTaxPaise = totalTax,
            cgstPaise = cgst,
            sgstPaise = sgst
        )
    }

    private val upiVpaRegex = Regex("^[a-zA-Z0-9._\\-]{2,}@[a-zA-Z0-9.\\-]{2,}$")

    fun isValidUpiVpa(vpa: String): Boolean = upiVpaRegex.matches(vpa.trim())

    private fun encodeQueryComponent(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun buildCustomUpiUri(
        upiId: String,
        payeeName: String,
        amountPaise: Long?,
        note: String = ""
    ): String {
        val cleanPa = upiId.trim()
        if (cleanPa.isEmpty()) return ""
        val cleanPn = payeeName.trim().ifEmpty { "BillPay Store" }
        val cleanTn = note.trim()
        val params = mutableListOf(
            "pa=${encodeQueryComponent(cleanPa)}",
            "pn=${encodeQueryComponent(cleanPn)}"
        )
        if (amountPaise != null && amountPaise > 0L) {
            params.add("am=${paiseToDecimalString(amountPaise)}")
        }
        params.add("cu=INR")
        if (cleanTn.isNotEmpty()) {
            params.add("tn=${encodeQueryComponent(cleanTn)}")
        }
        return "upi://pay?${params.joinToString("&")}"
    }

    fun buildUpiUri(
        upiId: String,
        storeName: String,
        amountPaise: Long,
        invoiceNumber: String
    ): String {
        val cleanPa = upiId.trim()
        val cleanPn = storeName.trim().ifEmpty { "BillPay Store" }
        val am = paiseToDecimalString(amountPaise)
        val tn = "Bill $invoiceNumber"
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", cleanPa)
            .appendQueryParameter("pn", cleanPn)
            .appendQueryParameter("am", am)
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", tn)
            .build()
            .toString()
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun formatDateTime(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", indiaLocale)
        return sdf.format(Date(epochMs))
    }

    fun formatDateOnly(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", indiaLocale)
        return sdf.format(Date(epochMs))
    }

    fun todayDateKey(epochMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun monthKey(epochMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMM", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun startOfTodayEpochMs(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfMonthEpochMs(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Strips control chars, newlines, and surrounding whitespace from scanned/entered barcodes.
     */
    fun cleanBarcode(raw: String): String {
        return raw
            .replace("\r", "")
            .replace("\n", "")
            .filterNot { it.isISOControl() }
            .trim()
    }

    /**
     * Compares two barcodes flexibly:
     * 1) Exact cleaned match (case-insensitive)
     * 2) Compact match (ignoring spaces, hyphens, underscores)
     * 3) Leading-zero equivalence for numeric EAN-13 / UPC-A codes (e.g., 12-digit UPC vs 0+12 EAN-13)
     */
    fun barcodesMatch(first: String, second: String): Boolean {
        val a = cleanBarcode(first)
        val b = cleanBarcode(second)
        if (a.isEmpty() || b.isEmpty()) return false
        if (a.equals(b, ignoreCase = true)) return true

        val compactA = a.replace(" ", "").replace("-", "").replace("_", "")
        val compactB = b.replace(" ", "").replace("-", "").replace("_", "")
        if (compactA.equals(compactB, ignoreCase = true)) return true

        if (compactA.all { it.isDigit() } && compactB.all { it.isDigit() }) {
            val trimmedA = compactA.trimStart('0')
            val trimmedB = compactB.trimStart('0')
            if (trimmedA.length >= 6 && trimmedA == trimmedB) {
                return true
            }
        }
        return false
    }

    fun findMatchingProductByBarcode(
        products: List<com.example.data.local.ProductEntity>,
        scannedBarcode: String
    ): com.example.data.local.ProductEntity? {
        val cleaned = cleanBarcode(scannedBarcode)
        if (cleaned.isEmpty()) return null

        val active = products.filter { it.active && it.barcode.isNotBlank() }
        // Priority 1: exact cleaned match
        active.firstOrNull { cleanBarcode(it.barcode) == cleaned }?.let { return it }
        // Priority 2: case-insensitive match
        active.firstOrNull { cleanBarcode(it.barcode).equals(cleaned, ignoreCase = true) }?.let { return it }
        // Priority 3: normalized / UPC-EAN leading-zero equivalence
        return active.firstOrNull { barcodesMatch(it.barcode, cleaned) }
    }
}
