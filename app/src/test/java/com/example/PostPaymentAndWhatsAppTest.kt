package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppLanguage
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StoreProfileEntity
import com.example.ui.billing.InvoiceSuccessScreen
import com.example.ui.billing.NewBillScreen
import com.example.ui.theme.BillPayTheme
import com.example.ui.viewmodel.CartLine
import com.example.ui.viewmodel.CartUiState
import com.example.ui.viewmodel.CompletedInvoiceState
import com.example.util.InvoicePdfAndPrint
import com.example.util.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PostPaymentAndWhatsAppTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleStore(upiId: String = "shanti@okicici"): StoreProfileEntity = StoreProfileEntity(
        userId = "u1",
        storeName = "Shanti Kirana",
        storeType = "KIRANA",
        phone = "9876543210",
        email = "shanti@example.com",
        address = "Market Road, Pune",
        stateName = "Maharashtra",
        gstin = "27ABCDE1234F1Z5",
        upiId = upiId,
        deviceCode = "M1",
        createdAtEpochMs = 1700000000000L,
        updatedAtEpochMs = 1700000000000L
    )

    private fun sampleBill(customerId: String? = "cust_1"): BillEntity = BillEntity(
        id = "bill_1",
        userId = "u1",
        invoiceNumber = "INV-20261214-0001",
        customerId = customerId,
        customerName = "Ramesh",
        subtotalPaise = 43400L,
        discountPaise = 0L,
        taxablePaise = 41334L,
        cgstPaise = 1033L,
        sgstPaise = 1033L,
        totalTaxPaise = 2066L,
        grandTotalPaise = 43400L,
        cashPaise = 43400L,
        upiPaise = 0L,
        cardPaise = 0L,
        udharPaise = 0L,
        cashTenderedPaise = 50000L,
        changeReturnedPaise = 6600L,
        paymentSummary = "CASH",
        itemsSummaryJson = "[]",
        billedAtEpochMs = 1700000000000L,
        createdAtEpochMs = 1700000000000L,
        updatedAtEpochMs = 1700000000000L
    )

    private fun sampleItems(): List<BillItemEntity> = listOf(
        BillItemEntity(
            id = "bi_1",
            billId = "bill_1",
            userId = "u1",
            productId = "p1",
            productName = "Amul Butter 100g",
            unit = "pack",
            quantity = 2,
            unitPricePaise = 6000L,
            gstRatePercent = 12,
            lineTotalPaise = 12000L,
            taxablePaise = 10714L,
            cgstPaise = 643L,
            sgstPaise = 643L
        ),
        BillItemEntity(
            id = "bi_2",
            billId = "bill_1",
            userId = "u1",
            productId = "p2",
            productName = "Basmati Rice 5kg",
            unit = "bag",
            quantity = 1,
            unitPricePaise = 31400L,
            gstRatePercent = 5,
            lineTotalPaise = 31400L,
            taxablePaise = 29905L,
            cgstPaise = 747L,
            sgstPaise = 748L
        )
    )

    @Test
    fun whatsappNormalizationSummaryAndPictureGenerationWorkCorrectly() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals("919876543210", InvoicePdfAndPrint.normalizeWhatsAppDigits("9876543210"))
        assertEquals("919876543210", InvoicePdfAndPrint.normalizeWhatsAppDigits("09876543210"))
        assertEquals("919876543210", InvoicePdfAndPrint.normalizeWhatsAppDigits("+91 98765-43210"))
        assertNull(InvoicePdfAndPrint.normalizeWhatsAppDigits("12345"))

        val store = sampleStore()
        val bill = sampleBill()
        val items = sampleItems()
        val upiUri = MoneyUtils.buildCustomUpiUri(
            upiId = store.upiId,
            payeeName = store.storeName,
            amountPaise = bill.grandTotalPaise,
            note = "Bill ${bill.invoiceNumber}"
        )

        val summary = InvoicePdfAndPrint.buildWhatsAppBillSummary(store, bill, items, upiUri)
        assertTrue(summary.contains("Shanti Kirana"))
        assertTrue(summary.contains("INV-20261214-0001"))
        assertTrue(summary.contains("Amul Butter 100g"))
        assertTrue(summary.contains("upi://pay"))

        val imageFile = InvoicePdfAndPrint.generateInvoiceImage(context, store, bill, items, upiUri)
        assertTrue(imageFile.exists())
        assertTrue(imageFile.name.endsWith(".png"))
        assertTrue(imageFile.length() > 1000L)
    }

    @Test
    fun scannerShowsLiveProductDetailsAndInlineQtySteppersWhenScanning() {
        val product = ProductEntity(
            id = "prod_1",
            userId = "u1",
            name = "Amul Butter 100g",
            category = "Dairy",
            barcode = "8901262010016",
            pricePaise = 6000L,
            gstRatePercent = 12,
            stockQty = 20,
            lowStockThreshold = 5,
            unit = "pack",
            photoUri = null,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        var cartState by mutableStateOf(CartUiState())

        composeTestRule.setContent {
            BillPayTheme {
                NewBillScreen(
                    products = listOf(product),
                    cartState = cartState,
                    heldBills = emptyList(),
                    language = AppLanguage.EN,
                    onAddToCart = {},
                    onUpdateCartQty = { productId, delta ->
                        val updated = cartState.lines.mapNotNull { line ->
                            if (line.product.id == productId) {
                                val nextQty = line.quantity + delta
                                if (nextQty <= 0) null else line.copy(quantity = nextQty)
                            } else line
                        }
                        cartState = cartState.copy(lines = updated)
                    },
                    onScanBarcode = { code ->
                        val match = MoneyUtils.findMatchingProductByBarcode(listOf(product), code)
                        if (match != null) {
                            val existing = cartState.lines.find { it.product.id == match.id }
                            val updated = if (existing != null) {
                                cartState.lines.map { if (it.product.id == match.id) it.copy(quantity = it.quantity + 1) else it }
                            } else {
                                cartState.lines + CartLine(match, 1)
                            }
                            cartState = cartState.copy(lines = updated)
                        }
                        match
                    },
                    onOpenCart = {},
                    onOpenHeldBills = {},
                    onGoToProducts = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("continuous_scan_button").performClick()
        composeTestRule.onNodeWithTag("barcode_manual_input").performTextInput("8901262010016")
        composeTestRule.onNodeWithTag("barcode_manual_add_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("scanner_bill_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanner_item_row_prod_1").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Amul Butter 100g") and hasAnyAncestor(hasTestTag("scanner_bill_list"))
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("• just added") and hasAnyAncestor(hasTestTag("scanner_bill_list"))
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("barcode_scanner_summary_pill")
            .assertTextContains("1 item", substring = true)

        composeTestRule.onNodeWithContentDescription("Increase Amul Butter 100g").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, cartState.itemCount)
        composeTestRule.onNodeWithTag("barcode_scanner_summary_pill")
            .assertTextContains("2 items", substring = true)

        composeTestRule.onNodeWithContentDescription("Decrease Amul Butter 100g").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, cartState.itemCount)
    }

    @Test
    fun invoiceSuccessDisplaysHeroHeadlineAutoUpiQrAndWhatsAppFeatures() {
        val customer = CustomerEntity(
            id = "cust_1",
            userId = "u1",
            name = "Ramesh",
            phone = "9876543210",
            notes = "",
            udharBalancePaise = 0L,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )

        composeTestRule.setContent {
            BillPayTheme {
                InvoiceSuccessScreen(
                    invoiceState = CompletedInvoiceState(bill = sampleBill(), items = sampleItems()),
                    storeProfile = sampleStore("shanti@okicici"),
                    customers = listOf(customer),
                    language = AppLanguage.EN,
                    onStartNextBill = {},
                    onGoHome = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("invoice_hero_headline")
            .assertIsDisplayed()
            .assertTextContains("₹434 received", substring = true)

        composeTestRule.onNodeWithTag("post_payment_upi_qr_bitmap")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_payment_share_qr_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_payment_copy_upi_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_payment_open_upi_button")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("whatsapp_phone_input")
            .performScrollTo()
            .assertTextContains("9876543210")
        composeTestRule.onNodeWithTag("whatsapp_share_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Send in WhatsApp", substring = true)
        composeTestRule.onNodeWithTag("whatsapp_order_delivery_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Send this order to home", substring = true)

        composeTestRule.onNodeWithTag("send_as_pdf_chip")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("whatsapp_share_button")
            .assertTextContains("Tax Invoice PDF + summary", substring = true)
    }

    @Test
    fun invoiceSuccessPromptsVpaAndGeneratesPostPaymentQrWhenStoreVpaMissing() {
        var savedVpa: String? = null

        composeTestRule.setContent {
            BillPayTheme {
                InvoiceSuccessScreen(
                    invoiceState = CompletedInvoiceState(bill = sampleBill(customerId = null), items = sampleItems()),
                    storeProfile = sampleStore(upiId = ""),
                    customers = emptyList(),
                    language = AppLanguage.EN,
                    onSaveStoreVpa = { vpa, onDone ->
                        savedVpa = vpa
                        onDone()
                    },
                    onStartNextBill = {},
                    onGoHome = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("post_payment_vpa_input")
            .performScrollTo()
            .performTextInput("myshop@okicici")
        composeTestRule.onNodeWithTag("post_payment_generate_qr_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("myshop@okicici", savedVpa)
        composeTestRule.onNodeWithTag("post_payment_upi_qr_bitmap")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
