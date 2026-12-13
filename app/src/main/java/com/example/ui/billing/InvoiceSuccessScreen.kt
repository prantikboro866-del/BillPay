package com.example.ui.billing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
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
    language: AppLanguage,
    onStartNextBill: () -> Unit,
    onGoHome: () -> Unit
) {
    val context = LocalContext.current
    val strings = BilingualStrings.of(language)
    BackHandler { onGoHome() }

    val bill = invoiceState.bill
    val items = invoiceState.items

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
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(EmeraldContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = strings.billSavedSuccess,
                tint = EmeraldAccent,
                modifier = Modifier.size(46.dp)
            )
        }

        Text(
            text = strings.billSavedSuccess,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = "${strings.invoiceNo}: ${bill.invoiceNumber}",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        // Invoice & GST Summary Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = storeProfile?.storeName?.ifBlank { "BillPay Store" } ?: "BillPay Store",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = MoneyUtils.formatDateTime(bill.billedAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!bill.customerName.isNullOrBlank()) {
                    Text(
                        text = "Customer: ${bill.customerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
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
                InvoiceRow(strings.cgst, MoneyUtils.formatPaise(bill.cgstPaise, true))
                InvoiceRow(strings.sgst, MoneyUtils.formatPaise(bill.sgstPaise, true))
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.grandTotal, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = MoneyUtils.formatPaise(bill.grandTotalPaise, true),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val paymentParts = buildList {
                    if (bill.cashPaise > 0L) add("${strings.cashMode}: ${MoneyUtils.formatPaise(bill.cashPaise, true)}")
                    if (bill.upiPaise > 0L) add("${strings.upiMode}: ${MoneyUtils.formatPaise(bill.upiPaise, true)}")
                    if (bill.cardPaise > 0L) add("${strings.cardMode}: ${MoneyUtils.formatPaise(bill.cardPaise, true)}")
                    if (bill.udharPaise > 0L) add("${strings.udharMode}: ${MoneyUtils.formatPaise(bill.udharPaise, true)}")
                }.joinToString(" • ")

                if (paymentParts.isNotBlank()) {
                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = paymentParts,
                                style = MaterialTheme.typography.labelLarge,
                                color = OnEmeraldContainer
                            )
                            if (bill.changeReturnedPaise > 0L) {
                                Text(
                                    text = "${strings.changeToReturn}: ${MoneyUtils.formatPaise(bill.changeReturnedPaise, true)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnEmeraldContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Share PDF & Print Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    InvoicePdfAndPrint.shareInvoicePdf(context, storeProfile, bill, items)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("share_pdf_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.sharePdfWhatsApp, maxLines = 1)
            }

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
                Text(strings.printReceipt, maxLines = 1)
            }
        }

        Button(
            onClick = onStartNextBill,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("start_next_bill_button")
        ) {
            Icon(Icons.Rounded.AddShoppingCart, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.startNextBill, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onGoHome,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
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
