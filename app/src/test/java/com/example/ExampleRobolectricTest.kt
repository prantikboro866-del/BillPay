package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppLanguage
import com.example.data.local.CustomerEntity
import com.example.data.local.StoreProfileEntity
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.theme.BillPayTheme
import com.example.ui.viewmodel.DashboardMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("BillPay", appName)
    }

    @Test
    fun `dashboard displays today sales bill count pending udhar ledger and quick actions`() {
        var newBillClicked = false
        var upiQrClicked = false
        var customersClicked = false

        val store = StoreProfileEntity(
            userId = "u1",
            storeName = "Sharma Kirana",
            storeType = "KIRANA",
            phone = "9876543210",
            email = "sharma@example.com",
            address = "Main Market",
            stateName = "Maharashtra",
            gstin = "",
            upiId = "sharma@okicici",
            deviceCode = "DEV1",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        val metrics = DashboardMetrics(
            todaySalesPaise = 425000L,
            todayBillCount = 12,
            todayAvgBillPaise = 35416L,
            cashInHandPaise = 210000L,
            pendingUdharPaise = 85000L,
            lowStockCount = 0,
            pendingSyncCount = 0
        )
        val customers = listOf(
            CustomerEntity(
                id = "c1",
                userId = "u1",
                name = "Ramesh Verma",
                phone = "9988776655",
                notes = "",
                udharBalancePaise = 85000L,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L
            )
        )

        composeTestRule.setContent {
            BillPayTheme {
                DashboardScreen(
                    storeProfile = store,
                    metrics = metrics,
                    recentBills = emptyList(),
                    customers = customers,
                    language = AppLanguage.EN,
                    isSyncing = false,
                    lastSyncEpochMs = 0L,
                    onToggleLanguage = {},
                    onSyncNow = {},
                    onOpenStoreSettings = {},
                    onStartNewBill = { newBillClicked = true },
                    onOpenProducts = {},
                    onOpenCustomers = { customersClicked = true },
                    onOpenExpenses = {},
                    onOpenUpiQr = { upiQrClicked = true },
                    onOpenBillDetail = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_today_sales_value").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_bill_count_value").assertTextEquals("12")

        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_new_bill_button"))
        composeTestRule.onNodeWithTag("quick_new_bill_button").performClick()

        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_upi_qr_button"))
        composeTestRule.onNodeWithTag("quick_upi_qr_button").performClick()

        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("udhar_ledger_card_c1"))
        composeTestRule.onNodeWithText("Ramesh Verma").assertIsDisplayed()
        composeTestRule.onNodeWithTag("udhar_ledger_card_c1").performClick()

        assertTrue(newBillClicked)
        assertTrue(upiQrClicked)
        assertTrue(customersClicked)
    }
}
