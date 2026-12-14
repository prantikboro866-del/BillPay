package com.example.ui.billing

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.CustomerEntity
import com.example.data.local.StoreProfileEntity
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.viewmodel.CompletedInvoiceState
import com.example.util.BilingualStrings
import com.example.util.InvoicePdfAndPrint
import com.example.util.MoneyUtils

@Composable
fun InvoiceSuccessScreen(
    invoiceState: CompletedInvoiceState,
    storeProfile: StoreProfileEntity?,
    customers: List<CustomerEntity> = emptyList(),
    language: AppLanguage,
    onSaveStoreVpa: (newVpa: String, onDone: () -> Unit) -> Unit = { _, _ -> },
    onStartNextBill: () -> Unit,
    onGoHome: () -> Unit
) {
    val context = LocalContext.current
    val strings = BilingualStrings.of(language)
    BackHandler { onGoHome() }

    val bill = invoiceState.bill
    val items = invoiceState.items
    val linkedCustomerPhone = remember(customers, bill.customerId) {
        customers.find { it.id == bill.customerId }?.phone.orEmpty()
    }

    var whatsappPhone by remember(bill.id, linkedCustomerPhone) {
        mutableStateOf(linkedCustomerPhone)
    }
    var sendAsPicture by remember(bill.id) { mutableStateOf(true) }

    val savedVpa = storeProfile?.upiId?.trim().orEmpty()
    var vpaInput by remember(savedVpa) { mutableStateOf(savedVpa) }
    var committedVpa by remember(savedVpa) { mutableStateOf(savedVpa) }
    var isEditingVpa by remember(savedVpa) { mutableStateOf(!MoneyUtils.isValidUpiVpa(savedVpa)) }
    val activeVpa = committedVpa.trim()
    val isInputVpaValid = MoneyUtils.isValidUpiVpa(vpaInput.trim())
    val isVpaValid = MoneyUtils.isValidUpiVpa(activeVpa)
    val storeName = storeProfile?.storeName?.ifBlank { "BillPay Store" } ?: "BillPay Store"

    val hasPartialUdhar = bill.udharPaise in 1L until bill.grandTotalPaise
    var useUdharAmountForQr by remember(bill.id) { mutableStateOf(hasPartialUdhar) }
    val qrAmountPaise = if (hasPartialUdhar && useUdharAmountForQr) bill.udharPaise else bill.grandTotalPaise

    val upiUri = remember(activeVpa, storeName, qrAmountPaise, bill.invoiceNumber, isVpaValid) {
        if (isVpaValid) {
            MoneyUtils.buildCustomUpiUri(
                upiId = activeVpa,
                payeeName = storeName,
                amountPaise = qrAmountPaise.takeIf { it > 0L },
                note = "Bill ${bill.invoiceNumber}"
            )
        } else {
            ""
        }
    }

    val qrBitmap = remember(upiUri, isEditingVpa) {
        if (!isEditingVpa && upiUri.isNotEmpty()) MoneyUtils.generateQrBitmap(upiUri, 512) else null
    }

    val totalItemQty = remember(items) { items.sumOf { it.quantity } }
    val isPureUdhar = bill.udharPaise == bill.grandTotalPaise && bill.grandTotalPaise > 0L
    val heroHeadline = if (isPureUdhar) {
        "${MoneyUtils.formatPaise(bill.grandTotalPaise)} billed (Udhar)"
    } else {
        "${MoneyUtils.formatPaise(bill.grandTotalPaise)} received"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(EmeraldContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = strings.billSavedSuccess,
                tint = EmeraldAccent,
                modifier = Modifier.size(44.dp)
            )
        }

        Text(
            text = heroHeadline,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("invoice_hero_headline")
        )

        Text(
            text = buildString {
                append(bill.paymentSummary)
                append(" • ")
                append(MoneyUtils.formatDateTime(bill.billedAtEpochMs))
                if (bill.changeReturnedPaise > 0L) {
                    append(" • Change ${MoneyUtils.formatPaise(bill.changeReturnedPaise)}")
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        // Invoice & Stock Summary Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.invoiceNo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = bill.invoiceNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                InvoiceRow("Items", "$totalItemQty (${items.size} lines)")
                InvoiceRow(
                    label = "${strings.cgst} + ${strings.sgst}",
                    value = MoneyUtils.formatPaise(bill.totalTaxPaise, true)
                )
                if (!bill.customerName.isNullOrBlank()) {
                    InvoiceRow("Customer", bill.customerName)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${item.quantity} ${item.unit} × ${MoneyUtils.formatPaise(item.unitPricePaise, true)} (GST ${item.gstRatePercent}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = MoneyUtils.formatPaise(item.lineTotalPaise, true),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                InvoiceRow(strings.subtotal, MoneyUtils.formatPaise(bill.subtotalPaise, true))
                if (bill.discountPaise > 0L) {
                    InvoiceRow(strings.discount, "-${MoneyUtils.formatPaise(bill.discountPaise, true)}")
                }
                InvoiceRow(strings.taxableValue, MoneyUtils.formatPaise(bill.taxablePaise, true))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.grandTotal, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = MoneyUtils.formatPaise(bill.grandTotalPaise, true),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    color = EmeraldContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Done,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Stock updated for all ${items.size} ${if (items.size == 1) "item" else "items"}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = OnEmeraldContainer
                        )
                    }
                }
            }
        }

        // Post-Payment UPI QR Card (Always available after payment)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("post_payment_upi_qr_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Store Payment UPI QR",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!isEditingVpa && isVpaValid) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = MoneyUtils.formatPaise(qrAmountPaise, true),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (hasPartialUdhar) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = useUdharAmountForQr,
                            onClick = { useUdharAmountForQr = true },
                            label = { Text("Pending Udhar (${MoneyUtils.formatPaise(bill.udharPaise)})") }
                        )
                        FilterChip(
                            selected = !useUdharAmountForQr,
                            onClick = { useUdharAmountForQr = false },
                            label = { Text("Full Bill (${MoneyUtils.formatPaise(bill.grandTotalPaise)})") }
                        )
                    }
                }

                if (qrBitmap != null) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("post_payment_upi_qr_bitmap")
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "UPI QR for ${MoneyUtils.formatPaise(qrAmountPaise)} to $activeVpa",
                            modifier = Modifier
                                .size(196.dp)
                                .padding(12.dp)
                        )
                    }

                    Text(
                        text = "$activeVpa • ${bill.invoiceNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                InvoicePdfAndPrint.shareUpiQrBitmap(
                                    context = context,
                                    qrBitmap = qrBitmap,
                                    storeName = storeName,
                                    vpa = activeVpa,
                                    amountPaise = qrAmountPaise,
                                    invoiceNumber = bill.invoiceNumber,
                                    upiUri = upiUri
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("post_payment_share_qr_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.shareQrImage, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("UPI Link", upiUri))
                                Toast.makeText(context, strings.upiLinkCopied, Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("post_payment_copy_upi_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.copyUpiLink, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(upiUri)))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, strings.noUpiAppFound, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("post_payment_open_upi_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.openInUpiApp)
                    }
                } else {
                    Text(
                        text = "Enter your store UPI ID below to generate a scannable payment QR for this bill.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = vpaInput,
                        onValueChange = { vpaInput = it.replace(" ", "") },
                        label = { Text(strings.storeVpaLabel) },
                        placeholder = { Text("yourstore@okicici") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_payment_vpa_input")
                    )
                    Button(
                        onClick = {
                            val cleanedVpa = vpaInput.trim()
                            if (MoneyUtils.isValidUpiVpa(cleanedVpa)) {
                                committedVpa = cleanedVpa
                                isEditingVpa = false
                                onSaveStoreVpa(cleanedVpa) {
                                    Toast.makeText(context, strings.vpaSavedDefault, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = isInputVpaValid,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("post_payment_generate_qr_button")
                    ) {
                        Text("Generate & Save Store UPI QR", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // WhatsApp Features Card (Picture / PDF toggle + Direct Chat + Order Update)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("whatsapp_features_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = whatsappPhone,
                    onValueChange = { whatsappPhone = it.take(15) },
                    label = { Text("Customer WhatsApp No. (Optional)") },
                    placeholder = { Text("10-digit mobile number or leave blank") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_phone_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Send as",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = sendAsPicture,
                            onClick = { sendAsPicture = true },
                            leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Picture") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("send_as_picture_chip")
                        )
                        FilterChip(
                            selected = !sendAsPicture,
                            onClick = { sendAsPicture = false },
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("PDF") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("send_as_pdf_chip")
                        )
                    }
                }

                Button(
                    onClick = {
                        InvoicePdfAndPrint.shareInvoiceViaWhatsApp(
                            context = context,
                            store = storeProfile,
                            bill = bill,
                            items = items,
                            sendAsPicture = sendAsPicture,
                            customerPhone = whatsappPhone,
                            upiUriForQr = upiUri.takeIf { it.isNotBlank() }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("whatsapp_share_button")
                ) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        val targetLabel = if (whatsappPhone.isNotBlank()) "Send in WhatsApp" else "Open in my WhatsApp"
                        Text(
                            text = targetLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (sendAsPicture) "Bill Picture + summary" else "Tax Invoice PDF + summary",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                Surface(
                    onClick = {
                        InvoicePdfAndPrint.openWhatsAppOrderMessage(
                            context = context,
                            store = storeProfile,
                            bill = bill,
                            items = items,
                            customerPhone = whatsappPhone,
                            upiUriForQr = upiUri.takeIf { it.isNotBlank() }
                        )
                    },
                    color = EmeraldContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_order_delivery_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = EmeraldAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Send this order to home",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = OnEmeraldContainer
                            )
                            Text(
                                text = "Share itemized WhatsApp order & UPI payment update",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnEmeraldContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        // Print & Next Bill Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    InvoicePdfAndPrint.printInvoicePdf(context, storeProfile, bill, items)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("print_bill_button")
            ) {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Print", maxLines = 1, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onStartNextBill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .height(54.dp)
                    .testTag("start_next_bill_button")
            ) {
                Text(strings.startNextBill, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }

        OutlinedButton(
            onClick = onGoHome,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("go_home_button")
        ) {
            Icon(Icons.Rounded.Home, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(strings.navHome)
        }
    }
}

@Composable
private fun InvoiceRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
