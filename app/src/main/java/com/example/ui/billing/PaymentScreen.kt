package com.example.ui.billing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.CustomerEntity
import com.example.data.local.StoreProfileEntity
import com.example.data.repository.PaymentSplitInput
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.viewmodel.CartUiState
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils

enum class PaymentTab {
    CASH, UPI, CARD, UDHAR, SPLIT
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PaymentScreen(
    cartState: CartUiState,
    storeProfile: StoreProfileEntity?,
    customers: List<CustomerEntity>,
    language: AppLanguage,
    onBack: () -> Unit,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onQuickAddCustomer: (name: String, phone: String, onCreated: (CustomerEntity) -> Unit) -> Unit,
    onCompletePayment: (PaymentSplitInput) -> Unit
) {
    val strings = BilingualStrings.of(language)
    BackHandler { onBack() }

    val totalPaise = cartState.grandTotalPaise
    var selectedTab by remember { mutableStateOf(PaymentTab.CASH) }

    // Cash state
    var cashTenderedPaise by remember(totalPaise) { mutableLongStateOf(totalPaise) }
    var cashInputStr by remember(totalPaise) {
        mutableStateOf(MoneyUtils.paiseToDecimalString(totalPaise))
    }

    // UPI fallback ID if store hasn't set one yet
    var customUpiId by remember(storeProfile) { mutableStateOf(storeProfile?.upiId ?: "") }

    // Split state
    var splitCashStr by remember { mutableStateOf("") }
    var splitUpiStr by remember { mutableStateOf("") }
    var splitCardStr by remember { mutableStateOf("") }
    var splitUdharStr by remember { mutableStateOf("") }

    var showCustomerPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.paymentTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Total Banner
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.grandTotal,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = MoneyUtils.formatPaise(totalPaise, showZeroDecimals = true),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (cartState.selectedCustomer != null) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = cartState.selectedCustomer.name,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Payment Mode Selector
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val tabs = listOf(
                    Triple(PaymentTab.CASH, strings.cashMode, Icons.Rounded.Payments),
                    Triple(PaymentTab.UPI, strings.upiMode, Icons.Rounded.QrCode2),
                    Triple(PaymentTab.CARD, strings.cardMode, Icons.Rounded.CreditCard),
                    Triple(PaymentTab.UDHAR, strings.udharMode, Icons.Rounded.AccountBalanceWallet),
                    Triple(PaymentTab.SPLIT, strings.splitMode, Icons.Rounded.Splitscreen)
                )
                tabs.forEach { (tab, label, icon) ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("payment_mode_${tab.name.lowercase()}")
                    )
                }
            }

            // Mode-specific UI
            when (selectedTab) {
                PaymentTab.CASH -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = cashInputStr,
                                onValueChange = { raw ->
                                    cashInputStr = raw
                                    cashTenderedPaise = MoneyUtils.parseRupeesToPaise(raw) ?: 0L
                                },
                                label = { Text(strings.cashReceived) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cash_tendered_input")
                            )

                            // Note buttons (₹10 to ₹500) + Exact
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        cashTenderedPaise = totalPaise
                                        cashInputStr = MoneyUtils.paiseToDecimalString(totalPaise)
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(strings.exactAmount, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        cashTenderedPaise = 0L
                                        cashInputStr = ""
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("₹0")
                                }
                                listOf(10, 20, 50, 100, 200, 500).forEach { noteRs ->
                                    Button(
                                        onClick = {
                                            cashTenderedPaise += noteRs * 100L
                                            cashInputStr = MoneyUtils.paiseToDecimalString(cashTenderedPaise)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("+₹$noteRs", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            val changePaise = (cashTenderedPaise - totalPaise).coerceAtLeast(0L)
                            Surface(
                                color = if (cashTenderedPaise >= totalPaise) EmeraldContainer else MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.changeToReturn,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (cashTenderedPaise >= totalPaise) OnEmeraldContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = if (cashTenderedPaise >= totalPaise) {
                                            MoneyUtils.formatPaise(changePaise, showZeroDecimals = true)
                                        } else {
                                            "Short by ${MoneyUtils.formatPaise(totalPaise - cashTenderedPaise, true)}"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (cashTenderedPaise >= totalPaise) OnEmeraldContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    onCompletePayment(
                                        PaymentSplitInput(
                                            cashPaise = totalPaise,
                                            cashTenderedPaise = cashTenderedPaise
                                        )
                                    )
                                },
                                enabled = cashTenderedPaise >= totalPaise,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("confirm_cash_payment_button")
                            ) {
                                Text(strings.confirmPayment, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                PaymentTab.UPI -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val isCheckoutVpaValid = MoneyUtils.isValidUpiVpa(customUpiId)
                            OutlinedTextField(
                                value = customUpiId,
                                onValueChange = { customUpiId = it.replace(" ", "") },
                                label = { Text(strings.upiId) },
                                placeholder = { Text("yourstore@upi") },
                                isError = customUpiId.isNotBlank() && !isCheckoutVpaValid,
                                supportingText = if (customUpiId.isNotBlank() && !isCheckoutVpaValid) {
                                    { Text(strings.invalidVpaError) }
                                } else null,
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_upi_vpa_input")
                            )

                            val qrBitmap = remember(customUpiId, totalPaise, storeProfile?.storeName, isCheckoutVpaValid) {
                                if (isCheckoutVpaValid) {
                                    val uri = MoneyUtils.buildCustomUpiUri(
                                        upiId = customUpiId,
                                        payeeName = storeProfile?.storeName ?: "BillPay Store",
                                        amountPaise = totalPaise,
                                        note = "Bill Payment"
                                    )
                                    MoneyUtils.generateQrBitmap(uri, 512)
                                } else null
                            }

                            if (qrBitmap != null) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "UPI QR Code for ${MoneyUtils.formatPaise(totalPaise)}",
                                        modifier = Modifier
                                            .size(220.dp)
                                            .padding(12.dp)
                                    )
                                }
                                Text(
                                    text = "${MoneyUtils.formatPaise(totalPaise, true)} → $customUpiId",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.scanQrToPay,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Enter your store UPI ID above to generate exact-amount QR code",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Button(
                                onClick = {
                                    onCompletePayment(PaymentSplitInput(upiPaise = totalPaise))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("confirm_upi_payment_button")
                            ) {
                                Text(strings.upiConfirmReceipt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                PaymentTab.CARD -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Swipe / Tap Card on POS Machine for ${MoneyUtils.formatPaise(totalPaise, true)}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Button(
                                onClick = {
                                    onCompletePayment(PaymentSplitInput(cardPaise = totalPaise))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("confirm_card_payment_button")
                            ) {
                                Text(strings.confirmPayment, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                PaymentTab.UDHAR -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showCustomerPicker = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("udhar_select_customer_button")
                            ) {
                                Icon(Icons.Rounded.PersonOutline, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = cartState.selectedCustomer?.name ?: strings.selectCustomerForUdhar
                                )
                            }

                            if (cartState.selectedCustomer != null) {
                                val newBal = cartState.selectedCustomer.udharBalancePaise + totalPaise
                                Text(
                                    text = "New Udhar Balance: ${MoneyUtils.formatPaise(newBal, true)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = {
                                    onCompletePayment(PaymentSplitInput(udharPaise = totalPaise))
                                },
                                enabled = cartState.selectedCustomer != null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("confirm_udhar_payment_button")
                            ) {
                                Text(strings.confirmPayment, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                PaymentTab.SPLIT -> {
                    val cPaise = MoneyUtils.parseRupeesToPaise(splitCashStr) ?: 0L
                    val uPaise = MoneyUtils.parseRupeesToPaise(splitUpiStr) ?: 0L
                    val cardP = MoneyUtils.parseRupeesToPaise(splitCardStr) ?: 0L
                    val udharP = MoneyUtils.parseRupeesToPaise(splitUdharStr) ?: 0L
                    val enteredSum = cPaise + uPaise + cardP + udharP
                    val remaining = totalPaise - enteredSum

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.remainingAmount, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = MoneyUtils.formatPaise(remaining, true),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (remaining == 0L) EmeraldAccent else MaterialTheme.colorScheme.error
                                )
                            }

                            OutlinedTextField(
                                value = splitCashStr,
                                onValueChange = { splitCashStr = it },
                                label = { Text("${strings.cashMode} (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                trailingIcon = {
                                    if (remaining > 0L) {
                                        TextButton(onClick = {
                                            splitCashStr = MoneyUtils.paiseToDecimalString(cPaise + remaining)
                                        }) { Text("Fill") }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("split_cash_input")
                            )
                            OutlinedTextField(
                                value = splitUpiStr,
                                onValueChange = { splitUpiStr = it },
                                label = { Text("${strings.upiMode} (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                trailingIcon = {
                                    if (remaining > 0L) {
                                        TextButton(onClick = {
                                            splitUpiStr = MoneyUtils.paiseToDecimalString(uPaise + remaining)
                                        }) { Text("Fill") }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("split_upi_input")
                            )
                            OutlinedTextField(
                                value = splitCardStr,
                                onValueChange = { splitCardStr = it },
                                label = { Text("${strings.cardMode} (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                trailingIcon = {
                                    if (remaining > 0L) {
                                        TextButton(onClick = {
                                            splitCardStr = MoneyUtils.paiseToDecimalString(cardP + remaining)
                                        }) { Text("Fill") }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("split_card_input")
                            )
                            OutlinedTextField(
                                value = splitUdharStr,
                                onValueChange = { splitUdharStr = it },
                                label = { Text("${strings.udharMode} (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                trailingIcon = {
                                    if (remaining > 0L) {
                                        TextButton(onClick = {
                                            splitUdharStr = MoneyUtils.paiseToDecimalString(udharP + remaining)
                                        }) { Text("Fill") }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("split_udhar_input")
                            )

                            if (udharP > 0L && cartState.selectedCustomer == null) {
                                OutlinedButton(
                                    onClick = { showCustomerPicker = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.selectCustomerForUdhar)
                                }
                            }

                            val splitValid = remaining == 0L && (udharP == 0L || cartState.selectedCustomer != null)
                            Button(
                                onClick = {
                                    onCompletePayment(
                                        PaymentSplitInput(
                                            cashPaise = cPaise,
                                            upiPaise = uPaise,
                                            cardPaise = cardP,
                                            udharPaise = udharP,
                                            cashTenderedPaise = cPaise
                                        )
                                    )
                                },
                                enabled = splitValid,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("confirm_split_payment_button")
                            ) {
                                Text(strings.confirmPayment, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomerPicker) {
        CustomerPickerSheet(
            customers = customers,
            strings = strings,
            onSelect = { cust ->
                onSelectCustomer(cust)
                showCustomerPicker = false
            },
            onCreate = { name, phone ->
                onQuickAddCustomer(name, phone) { created ->
                    onSelectCustomer(created)
                    showCustomerPicker = false
                }
            },
            onDismiss = { showCustomerPicker = false }
        )
    }
}
