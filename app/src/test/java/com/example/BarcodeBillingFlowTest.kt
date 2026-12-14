package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.AppLanguage
import com.example.data.local.AppPreferences
import com.example.data.local.ProductEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.BillPayRepository
import com.example.data.repository.CartLineInput
import com.example.data.repository.PaymentSplitInput
import com.example.ui.billing.CartScreen
import com.example.ui.billing.NewBillScreen
import com.example.ui.theme.BillPayTheme
import com.example.ui.viewmodel.CartLine
import com.example.ui.viewmodel.CartUiState
import com.example.util.MoneyUtils
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BarcodeBillingFlowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repository: BillPayRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:abcdef")
                    .setProjectId("billpay-test")
                    .setApiKey("test-api-key")
                    .build()
            )
        }
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillPayRepository(
            db = db,
            remote = FirestoreSyncRepository(context),
            prefs = AppPreferences(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun saveProductWithBarcode_findByNormalizedBarcode_andCompleteBillAtomicallyUpdatesStockAndUdhar() = runBlocking {
        val userId = "store_user_1"
        repository.saveStoreProfile(
            userId = userId,
            storeName = "Shanti Kirana",
            storeType = "KIRANA",
            phone = "9876543210",
            email = "shanti@example.com",
            address = "Market Road",
            stateName = "Maharashtra",
            gstin = "",
            upiId = "shanti@okicici"
        )
        val savedProduct = repository.saveProduct(
            userId = userId,
            existingId = null,
            name = "Tata Salt 1kg",
            category = "Groceries",
            barcode = "890105889123\n",
            pricePaise = 2800L,
            gstRatePercent = 5,
            stockQty = 15,
            lowStockThreshold = 3,
            unit = "pack",
            photoUri = null
        )

        // Exact match, leading-zero EAN-13 match, and whitespace/newline tolerance
        assertEquals(savedProduct.id, repository.findProductByBarcode(userId, "890105889123")?.id)
        assertEquals(savedProduct.id, repository.findProductByBarcode(userId, "0890105889123\r\n")?.id)

        val customer = repository.saveCustomer(userId, null, "Ramesh", "9988776655", "")
        val (bill, items) = repository.completeBill(
            userId = userId,
            lines = listOf(CartLineInput(savedProduct, 2)),
            discountPaise = 0L,
            customer = customer,
            payment = PaymentSplitInput(udharPaise = 5600L),
            resumedHeldBillId = null
        )

        assertTrue(bill.invoiceNumber.startsWith("INV-"))
        assertEquals(1, items.size)
        assertEquals(5600L, bill.grandTotalPaise)

        val updatedProduct = db.productDao().getById(userId, savedProduct.id)
        assertNotNull(updatedProduct)
        assertEquals(13, updatedProduct!!.stockQty)

        val updatedCustomer = db.customerDao().getById(userId, customer.id)
        assertEquals(5600L, updatedCustomer!!.udharBalancePaise)
    }

    @Test
    fun continuousBarcodeScannerAddsProductToCartAndShowsLiveCartAction() {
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
        var openedCart = false

        composeTestRule.setContent {
            BillPayTheme {
                NewBillScreen(
                    products = listOf(product),
                    cartState = cartState,
                    heldBills = emptyList(),
                    language = AppLanguage.EN,
                    onAddToCart = { p ->
                        val existing = cartState.lines.find { it.product.id == p.id }
                        val updated = if (existing != null) {
                            cartState.lines.map { if (it.product.id == p.id) it.copy(quantity = it.quantity + 1) else it }
                        } else {
                            cartState.lines + CartLine(p, 1)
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
                    onOpenCart = { openedCart = true },
                    onOpenHeldBills = {},
                    onGoToProducts = {}
                )
            }
        }

        // 1. Open continuous scanner and add product by scanned barcode
        composeTestRule.onNodeWithTag("continuous_scan_button").performClick()
        composeTestRule.onNodeWithTag("barcode_manual_input").performTextInput("8901262010016")
        composeTestRule.onNodeWithTag("barcode_manual_add_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, cartState.itemCount)
        assertEquals(6000L, cartState.grandTotalPaise)
        composeTestRule.onNodeWithTag("barcode_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("barcode_scanner_cart_button").assertIsDisplayed()

        // 2. Scan same barcode again (via manual IME Done) -> qty increments to 2
        composeTestRule.onNodeWithTag("barcode_manual_input").performTextInput("8901262010016")
        composeTestRule.onNodeWithTag("barcode_manual_input").performImeAction()
        composeTestRule.waitForIdle()

        assertEquals(2, cartState.itemCount)
        assertEquals(12000L, cartState.grandTotalPaise)

        // 3. Tap live View Cart button inside scanner
        composeTestRule.onNodeWithTag("barcode_scanner_cart_button").performClick()
        assertTrue(openedCart)
    }

    @Test
    fun posSearchInputImeActionScansAndAddsMatchingBarcodeToCart() {
        val product = ProductEntity(
            id = "prod_2",
            userId = "u1",
            name = "Maggi Noodles",
            category = "Snacks",
            barcode = "8901058000123",
            pricePaise = 1400L,
            gstRatePercent = 12,
            stockQty = 30,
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
                    onScanBarcode = { code ->
                        val match = MoneyUtils.findMatchingProductByBarcode(listOf(product), code)
                        if (match != null) {
                            cartState = cartState.copy(lines = cartState.lines + CartLine(match, 1))
                        }
                        match
                    },
                    onOpenCart = {},
                    onOpenHeldBills = {},
                    onGoToProducts = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("pos_search_input").performTextInput("8901058000123")
        composeTestRule.onNodeWithTag("pos_search_input").performImeAction()
        composeTestRule.waitForIdle()

        assertEquals(1, cartState.itemCount)
        composeTestRule.onNodeWithTag("floating_cart_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("floating_cart_bar").assertTextContains("₹14.00", substring = true)
    }

    @Test
    fun cartDiscountDecimalInputDoesNotResetMidTyping() {
        val product = ProductEntity(
            id = "prod_3",
            userId = "u1",
            name = "Cooking Oil 1L",
            category = "Groceries",
            barcode = "",
            pricePaise = 15000L,
            gstRatePercent = 5,
            stockQty = 10,
            lowStockThreshold = 2,
            unit = "L",
            photoUri = null,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        var cartState by mutableStateOf(CartUiState(lines = listOf(CartLine(product, 1))))

        composeTestRule.setContent {
            BillPayTheme {
                CartScreen(
                    cartState = cartState,
                    customers = emptyList(),
                    language = AppLanguage.EN,
                    onBack = {},
                    onUpdateQty = { _, _ -> },
                    onSetDiscountPaise = { disc -> cartState = cartState.copy(discountPaise = disc) },
                    onSelectCustomer = {},
                    onQuickAddCustomer = { _, _, _ -> },
                    onHoldBill = {},
                    onProceedToPayment = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("bill_discount_input").performTextInput("12.50")
        composeTestRule.waitForIdle()

        assertEquals(1250L, cartState.discountPaise)
        assertEquals(13750L, cartState.grandTotalPaise)
        composeTestRule.onNodeWithTag("bill_discount_input").assertTextContains("12.50")
    }
}
