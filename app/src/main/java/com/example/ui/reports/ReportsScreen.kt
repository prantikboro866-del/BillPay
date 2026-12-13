package com.example.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.ExpenseEntity
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.RoseError
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils

enum class ReportPeriod {
    TODAY, MONTH
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    bills: List<BillEntity>,
    monthBillItems: List<BillItemEntity>,
    expenses: List<ExpenseEntity>,
    language: AppLanguage,
    onOpenExpenses: () -> Unit
) {
    val strings = BilingualStrings.of(language)
    var period by remember { mutableStateOf(ReportPeriod.TODAY) }

    val startEpoch = remember(period) {
        if (period == ReportPeriod.TODAY) MoneyUtils.startOfTodayEpochMs() else MoneyUtils.startOfMonthEpochMs()
    }

    val periodBills = remember(bills, startEpoch) {
        bills.filter { it.billedAtEpochMs >= startEpoch }
    }
    val periodBillIds = remember(periodBills) { periodBills.map { it.id }.toSet() }
    val periodItems = remember(monthBillItems, periodBillIds) {
        monthBillItems.filter { it.billId in periodBillIds }
    }
    val periodExpenses = remember(expenses, startEpoch) {
        expenses.filter { it.occurredAtEpochMs >= startEpoch }
    }

    val totalSales = periodBills.sumOf { it.grandTotalPaise }
    val totalGst = periodBills.sumOf { it.totalTaxPaise }
    val totalCgst = periodBills.sumOf { it.cgstPaise }
    val totalSgst = periodBills.sumOf { it.sgstPaise }
    val totalExpenses = periodExpenses.sumOf { it.amountPaise }

    val cashTotal = periodBills.sumOf { it.cashPaise }
    val upiTotal = periodBills.sumOf { it.upiPaise }
    val cardTotal = periodBills.sumOf { it.cardPaise }
    val udharTotal = periodBills.sumOf { it.udharPaise }

    val topProducts = remember(periodItems) {
        periodItems.groupBy { it.productName }
            .map { (name, items) ->
                Triple(name, items.sumOf { it.quantity }, items.sumOf { it.lineTotalPaise })
            }
            .sortedByDescending { it.third }
            .take(5)
    }

    val gstByRate = remember(periodItems) {
        periodItems.groupBy { it.gstRatePercent }
            .map { (rate, items) ->
                Triple(rate, items.sumOf { it.taxablePaise }, items.sumOf { it.cgstPaise + it.sgstPaise })
            }
            .sortedBy { it.first }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.reportsTitle, fontWeight = FontWeight.Bold) },
                actions = {
                    OutlinedButton(
                        onClick = onOpenExpenses,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CurrencyRupee,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(strings.expensesTab, color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Period Toggle
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = period == ReportPeriod.TODAY,
                        onClick = { period = ReportPeriod.TODAY },
                        label = { Text(strings.todayPeriod, fontWeight = FontWeight.SemiBold) }
                    )
                    FilterChip(
                        selected = period == ReportPeriod.MONTH,
                        onClick = { period = ReportPeriod.MONTH },
                        label = { Text(strings.monthPeriod, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            // Sales + Expenses Summary Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        label = if (period == ReportPeriod.TODAY) strings.todaysSales else strings.monthPeriod,
                        value = MoneyUtils.formatPaise(totalSales),
                        sub = "${periodBills.size} ${strings.billCount}",
                        accent = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        label = strings.expensesTab,
                        value = MoneyUtils.formatPaise(totalExpenses),
                        sub = "${periodExpenses.size} entries",
                        accent = RoseError,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Payment Type Breakdown
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.paymentBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val denominator = totalSales.coerceAtLeast(1L).toFloat()
                        PaymentBarRow(strings.cashMode, cashTotal, cashTotal / denominator, EmeraldAccent)
                        PaymentBarRow(strings.upiMode, upiTotal, upiTotal / denominator, IndigoPrimary)
                        PaymentBarRow(strings.cardMode, cardTotal, cardTotal / denominator, AmberSecondary)
                        PaymentBarRow(strings.udharMode, udharTotal, udharTotal / denominator, RoseError)
                    }
                }
            }

            // GST Summary
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.gstCollectedSummary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total GST", style = MaterialTheme.typography.bodyMedium)
                            Text(MoneyUtils.formatPaise(totalGst, true), fontWeight = FontWeight.Bold, color = IndigoPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${strings.cgst} + ${strings.sgst}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${MoneyUtils.formatPaise(totalCgst, true)} + ${MoneyUtils.formatPaise(totalSgst, true)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (gstByRate.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            gstByRate.forEach { (rate, taxable, tax) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("GST $rate% (Taxable ${MoneyUtils.formatPaise(taxable)})", style = MaterialTheme.typography.bodySmall)
                                    Text(MoneyUtils.formatPaise(tax, true), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Top Products
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.topProducts, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (topProducts.isEmpty()) {
                            Text("No sales data in this period yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            topProducts.forEachIndexed { idx, (name, qty, rev) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${idx + 1}. $name (×$qty)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(MoneyUtils.formatPaise(rev, true), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
            Spacer(Modifier.height(2.dp))
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PaymentBarRow(
    label: String,
    amountPaise: Long,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(MoneyUtils.formatPaise(amountPaise, true), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}
