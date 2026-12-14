package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.local.AppLanguage
import com.example.data.local.StoreProfileEntity
import com.example.ui.billing.UpiQrGeneratorScreen
import com.example.ui.theme.BillPayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpiQrGeneratorScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStore = StoreProfileEntity(
        userId = "u1",
        storeName = "Shree Ganesh Kirana",
        storeType = "KIRANA",
        phone = "9876543210",
        email = "ganesh@example.com",
        address = "Station Road",
        stateName = "Maharashtra",
        gstin = "",
        upiId = "ganeshkirana@okicici",
        deviceCode = "DEV1",
        createdAtEpochMs = 1L,
        updatedAtEpochMs = 1L
    )

    @Test
    fun upiQrScreenGeneratesQrForCustomVpaAndAmount() {
        var savedVpa = ""

        composeTestRule.setContent {
            BillPayTheme {
                UpiQrGeneratorScreen(
                    storeProfile = sampleStore,
                    language = AppLanguage.EN,
                    onBack = {},
                    onSaveStoreVpa = { newVpa, onDone ->
                        savedVpa = newVpa
                        onDone()
                    }
                )
            }
        }

        composeTestRule.waitForIdle()

        // Default VPA renders valid open-amount QR standee
        composeTestRule.onNodeWithTag("upi_qr_bitmap_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("upi_qr_display_amount").assertTextContains("₹ •••")

        // Enter custom bill amount and check standee updates
        composeTestRule.onNodeWithTag("upi_qr_amount_input").performScrollTo().performTextInput("250.50")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("upi_qr_display_amount").performScrollTo().assertTextContains("₹250.50")

        // Preset +₹100 chip adds ₹100
        composeTestRule.onNodeWithText("+₹100").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("upi_qr_display_amount").performScrollTo().assertTextContains("₹350.50")

        // Reset to open amount
        composeTestRule.onNodeWithTag("upi_qr_clear_amount").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("upi_qr_display_amount").performScrollTo().assertTextContains("₹ •••")

        // Customize store VPA and persist it as default
        composeTestRule.onNodeWithTag("upi_qr_vpa_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("upi_qr_vpa_input").performTextInput("ganeshpay@okaxis")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("save_default_vpa_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("ganeshpay@okaxis", savedVpa)
    }
}
