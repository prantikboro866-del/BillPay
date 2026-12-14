package com.example

import com.example.data.local.ProductEntity
import com.example.util.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyUtilsTest {

    @Test
    fun inclusiveGstSplitsExactPaiseIntoCgstAndSgst() {
        // ₹105.00 inclusive of 5% GST => tax = 10500 * 5 / 105 = 500 paise (₹5.00), taxable = 10000
        val split5 = MoneyUtils.calculateInclusiveGst(10500L, 5)
        assertEquals(10000L, split5.taxablePaise)
        assertEquals(500L, split5.totalTaxPaise)
        assertEquals(250L, split5.cgstPaise)
        assertEquals(250L, split5.sgstPaise)

        // Odd-paise tax split preserves exact sum: cgst + sgst == totalTaxPaise
        val split18 = MoneyUtils.calculateInclusiveGst(1000L, 18) // ₹10.00 @ 18% => 1000*18/118 = 152.54 -> 153 paise
        assertEquals(153L, split18.totalTaxPaise)
        assertEquals(split18.totalTaxPaise, split18.cgstPaise + split18.sgstPaise)
        assertEquals(1000L, split18.taxablePaise + split18.totalTaxPaise)
    }

    @Test
    fun parseRupeesToPaiseIsExactInteger() {
        assertEquals(14950L, MoneyUtils.parseRupeesToPaise("149.50"))
        assertEquals(20000L, MoneyUtils.parseRupeesToPaise("200"))
        assertEquals("149.50", MoneyUtils.paiseToDecimalString(14950L))
    }

    @Test
    fun customUpiUriSupportsExactAndOpenAmounts() {
        val exactUri = MoneyUtils.buildCustomUpiUri(
            upiId = "ramkirana@okicici",
            payeeName = "Ram Kirana",
            amountPaise = 25050L,
            note = "Counter Order"
        )
        assertEquals(
            "upi://pay?pa=ramkirana%40okicici&pn=Ram%20Kirana&am=250.50&cu=INR&tn=Counter%20Order",
            exactUri
        )

        val openUri = MoneyUtils.buildCustomUpiUri(
            upiId = "ramkirana@okicici",
            payeeName = "Ram Kirana",
            amountPaise = null,
            note = ""
        )
        assertEquals(
            "upi://pay?pa=ramkirana%40okicici&pn=Ram%20Kirana&cu=INR",
            openUri
        )
        assertFalse(openUri.contains("&am="))
    }

    @Test
    fun upiVpaValidationRejectsMalformedAddresses() {
        assertTrue(MoneyUtils.isValidUpiVpa("ram.kirana@okaxis"))
        assertTrue(MoneyUtils.isValidUpiVpa("9876543210@ybl"))
        assertFalse(MoneyUtils.isValidUpiVpa("ramkirana"))
        assertFalse(MoneyUtils.isValidUpiVpa("@upi"))
        assertFalse(MoneyUtils.isValidUpiVpa("bad vpa@upi"))
    }

    @Test
    fun barcodeMatchingHandlesWhitespaceCaseAndUpcEanLeadingZero() {
        assertEquals("890123456789", MoneyUtils.cleanBarcode("  890123456789\r\n "))
        assertTrue(MoneyUtils.barcodesMatch("890123456789", "0890123456789"))
        assertTrue(MoneyUtils.barcodesMatch("ab-1234", "AB 1234"))
        assertFalse(MoneyUtils.barcodesMatch("890123", ""))

        val catalog = listOf(
            ProductEntity(
                id = "p1",
                userId = "u1",
                name = "Parle-G Gold",
                category = "Snacks",
                barcode = "890171912543",
                pricePaise = 1000L,
                gstRatePercent = 5,
                stockQty = 20,
                lowStockThreshold = 5,
                unit = "pack",
                photoUri = null,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L
            ),
            ProductEntity(
                id = "p_inactive",
                userId = "u1",
                name = "Archived Item",
                category = "Snacks",
                barcode = "99999999",
                pricePaise = 500L,
                gstRatePercent = 0,
                stockQty = 5,
                lowStockThreshold = 1,
                unit = "pcs",
                photoUri = null,
                active = false,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L
            )
        )

        assertEquals("p1", MoneyUtils.findMatchingProductByBarcode(catalog, "0890171912543\n")?.id)
        assertNotNull(MoneyUtils.findMatchingProductByBarcode(catalog, "890-1719-12543"))
        assertNull(MoneyUtils.findMatchingProductByBarcode(catalog, "99999999"))
    }
}
