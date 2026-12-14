package com.example.ui.billing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.CustomerEntity
import com.example.data.local.HeldBillEntity
import com.example.ui.viewmodel.CartLine
import com.example.ui.viewmodel.CartUiState
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    cartState: CartUiState,
    customers: List<CustomerEntity>,
    language: AppLanguage,
    onBack: () -> Unit,
    onUpdateQty: (productId: String, delta: Int) -> Unit,
    onSetDiscountPaise: (Long) -> Unit,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onQuickAddCustomer: (name: String, phone: String, onCreated: (CustomerEntity) -> Unit) -> Unit,
    onHoldBill: (label: String) -> Unit,
    onProceedToPayment: () -> Unit
) {
    val strings = BilingualStrings.of(language)
    BackHandler { onBack() }

    var discountInput by remember(cartState.resumedHeldBillId, cartState.lines.isEmpty()) {
        mutableStateOf(
            if (cartState.discountPaise > 0L) MoneyUtils.paiseToDecimalString(cartState.discountPaise) else ""
        )
    }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showHoldDialog by remember { mutableStateOf(false) }

    val (taxablePaise, cgstPaise, sgstPaise) = cartState.gstBreakdown

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.cartTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (cartState.lines.isNotEmpty()) {
                        TextButton(
                            onClick = { showHoldDialog = true },
                            modifier = Modifier.testTag("hold_bill_button")
                        ) {
                            Icon(
                                Icons.Rounded.PauseCircleOutline,
                                contentDescription = strings.holdBill,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(strings.holdBill, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            if (cartState.lines.isNotEmpty()) {
                Surface(
                    shadowElevation = 10.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.grandTotal, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = MoneyUtils.formatPaise(cartState.grandTotalPaise, showZeroDecimals = true),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onProceedToPayment,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("proceed_to_payment_button")
                        ) {
                            Text(
                                text = strings.proceedToPay,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (cartState.lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Cart is empty", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onBack) {
                        Text(strings.newBill)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(cartState.lines, key = { it.product.id }) { line ->
                    CartLineCard(
                        line = line,
                        onDecrease = { onUpdateQty(line.product.id, -1) },
                        onIncrease = { onUpdateQty(line.product.id, 1) }
                    )
                }

                // Customer Selector + Discount
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            OutlinedButton(
                                onClick = { showCustomerPicker = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("select_customer_button")
                            ) {
                                Icon(Icons.Rounded.PersonOutline, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = cartState.selectedCustomer?.let {
                                        "${it.name} (${it.phone.ifBlank { "No phone" }})"
                                    } ?: "${strings.selectCustomerOptional}: ${strings.walkInCustomer}"
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { raw ->
                                    discountInput = raw
                                    val parsed = MoneyUtils.parseRupeesToPaise(raw) ?: 0L
                                    onSetDiscountPaise(parsed)
                                },
                                label = { Text(strings.discountRs) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bill_discount_input")
                            )
                        }
                    }
                }

                // GST Summary Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.gstInclusiveSummary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            SummaryRow(strings.subtotal, MoneyUtils.formatPaise(cartState.subtotalPaise, true))
                            if (cartState.effectiveDiscountPaise > 0L) {
                                SummaryRow(strings.discount, "-${MoneyUtils.formatPaise(cartState.effectiveDiscountPaise, true)}")
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            SummaryRow(strings.taxableValue, MoneyUtils.formatPaise(taxablePaise, true))
                            SummaryRow(strings.cgst, MoneyUtils.formatPaise(cgstPaise, true))
                            SummaryRow(strings.sgst, MoneyUtils.formatPaise(sgstPaise, true))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            SummaryRow(
                                label = strings.grandTotal,
                                value = MoneyUtils.formatPaise(cartState.grandTotalPaise, true),
                                bold = true
                            )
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

    if (showHoldDialog) {
        var label by remember { mutableStateOf(cartState.selectedCustomer?.name ?: "") }
        AlertDialog(
            onDismissRequest = { showHoldDialog = false },
            title = { Text(strings.holdBill) },
            text = {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Customer / Reference Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onHoldBill(label)
                    showHoldDialog = false
                }) {
                    Text(strings.holdBill)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHoldDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun CartLineCard(
    line: CartLine,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val gst = MoneyUtils.calculateInclusiveGst(line.lineTotalPaise, line.product.gstRatePercent)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(line.product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "${MoneyUtils.formatPaise(line.product.pricePaise, true)} / ${line.product.unit} • GST ${line.product.gstRatePercent}% (${MoneyUtils.formatPaise(gst.totalTaxPaise, true)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrease,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                }
                Text(
                    text = "${line.quantity}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                IconButton(
                    onClick = onIncrease,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = MoneyUtils.formatPaise(line.lineTotalPaise, true),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeldBillsSheet(
    heldBills: List<HeldBillEntity>,
    language: AppLanguage,
    onResume: (HeldBillEntity) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = BilingualStrings.of(language)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.heldBills, style = MaterialTheme.typography.headlineMedium)
            if (heldBills.isEmpty()) {
                Text("No held bills", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                heldBills.forEach { held ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(held.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${held.itemCount} items • ${MoneyUtils.formatPaise(held.totalPaise, true)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { onDelete(held.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete)
                            }
                            Button(onClick = { onResume(held); onDismiss() }) {
                                Text(strings.resumeBill)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerPickerSheet(
    customers: List<CustomerEntity>,
    strings: com.example.util.AppStrings,
    onSelect: (CustomerEntity?) -> Unit,
    onCreate: (name: String, phone: String) -> Unit,
    onDismiss: () -> Unit
) {
    var quickName by remember { mutableStateOf("") }
    var quickPhone by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.selectCustomerOptional, style = MaterialTheme.typography.titleLarge)

            OutlinedButton(
                onClick = { onSelect(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(strings.walkInCustomer)
            }

            // Quick add customer inline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quickName,
                    onValueChange = { quickName = it },
                    label = { Text(strings.customerName) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = quickPhone,
                    onValueChange = { quickPhone = it.take(15) },
                    label = { Text(strings.phone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                IconButton(
                    onClick = {
                        if (quickName.isNotBlank()) {
                            onCreate(quickName, quickPhone)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        Icons.Rounded.PersonAdd,
                        contentDescription = strings.addCustomer,
                        tint = MaterialTheme.colorScheme.onSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(customers, key = { it.id }) { cust ->
                    Surface(
                        onClick = { onSelect(cust) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(cust.name, style = MaterialTheme.typography.titleSmall)
                                if (cust.phone.isNotBlank()) {
                                    Text(cust.phone, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (cust.udharBalancePaise > 0L) {
                                Text(
                                    text = "Udhar ${MoneyUtils.formatPaise(cust.udharBalancePaise)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
