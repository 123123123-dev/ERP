package com.example.features.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lib.accounting.DoubleEntryEngine
import com.example.lib.math.InventoryScienceEngine
import com.example.types.ErpModule
import com.example.types.RbacPermissions
import com.example.types.StockStatus
import com.example.types.UserRole
import com.example.ui.components.EnterpriseCard
import com.example.ui.components.KpiTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.Amber400
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate700
import com.example.viewmodel.ErpWorkspaceData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

@Composable
fun DashboardScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    onNavigate: (ErpModule) -> Unit
) {
    val activeBranch = data.settings.activeBranchId
    val currency = data.currencyCode
    val perms = remember(role) { RbacPermissions.forRole(role) }

    val scopedProducts = remember(data.products, activeBranch) {
        if (activeBranch == "ALL") data.products else data.products.filter { it.branchId == activeBranch }
    }
    val scopedInvoices = remember(data.invoices, activeBranch) {
        if (activeBranch == "ALL") data.invoices else data.invoices.filter { it.branchId == activeBranch }
    }
    val scopedLedger = remember(data.ledgerEntries, activeBranch) {
        if (activeBranch == "ALL") data.ledgerEntries else data.ledgerEntries.filter { it.branchId == activeBranch }
    }
    val scopedBookings = remember(data.bookings, activeBranch) {
        if (activeBranch == "ALL") data.bookings else data.bookings.filter { it.branchId == activeBranch }
    }

    val pnl = remember(scopedLedger) { DoubleEntryEngine.computeProfitAndLoss(scopedLedger) }
    val totalSales = remember(scopedInvoices) { scopedInvoices.sumOf { it.totalAmount } }
    val receivables = remember(scopedInvoices) {
        scopedInvoices.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
    }

    val analyzedInventory = remember(scopedProducts) {
        scopedProducts.map { it to InventoryScienceEngine.analyzeProduct(it) }
    }
    val inventoryCostValue = remember(analyzedInventory) { analyzedInventory.sumOf { it.second.stockCostValue } }
    val lowStockAlerts = remember(analyzedInventory) {
        analyzedInventory.filter { it.second.status != StockStatus.OPTIMAL }
    }
    val activeBookings = remember(scopedBookings) {
        scopedBookings.filter { it.status == "SCHEDULED" || it.status == "CONFIRMED" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Quick Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onNavigate(ErpModule.POS) },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_pos_button")
                ) {
                    Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("POS Checkout", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onNavigate(ErpModule.INVOICES) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_invoice_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Invoice")
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        title = "Gross Sales Volume",
                        value = InventoryScienceEngine.formatCompactMoney(totalSales, currency),
                        subtitle = "${scopedInvoices.size} invoices in scope",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = Emerald400,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = if (perms.canViewMarginsAndCost) "Net Profit (P&L)" else "Open Receivables",
                        value = if (perms.canViewMarginsAndCost) {
                            InventoryScienceEngine.formatCompactMoney(pnl.netProfit, currency)
                        } else {
                            InventoryScienceEngine.formatCompactMoney(receivables, currency)
                        },
                        subtitle = if (perms.canViewMarginsAndCost) {
                            "Gross margin ${String.format(Locale.US, "%.1f", pnl.grossMarginPercent)}%"
                        } else {
                            "Margin hidden for Cashier"
                        },
                        icon = Icons.Default.AccountBalance,
                        accentColor = if (perms.canViewMarginsAndCost && pnl.netProfit < 0) Rose400 else Cyan400,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        title = if (perms.canViewMarginsAndCost) "Stock Cost Valuation" else "Active SKUs",
                        value = if (perms.canViewMarginsAndCost) {
                            InventoryScienceEngine.formatCompactMoney(inventoryCostValue, currency)
                        } else {
                            "${scopedProducts.size} SKUs"
                        },
                        subtitle = "${lowStockAlerts.size} reorder alerts",
                        icon = Icons.Default.Inventory2,
                        accentColor = if (lowStockAlerts.isNotEmpty()) Amber400 else Emerald400,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "Upcoming Bookings",
                        value = "${activeBookings.size}",
                        subtitle = "Active appointments",
                        icon = Icons.Default.CalendarMonth,
                        accentColor = Cyan400,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Revenue vs COGS & Opex Canvas Chart (Gated by margin permissions)
        if (perms.canViewMarginsAndCost) {
            item {
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "Revenue vs COGS & Expenses",
                        subtitle = "Derived directly from Double-Entry General Ledger"
                    )
                    Spacer(Modifier.height(14.dp))
                    FinancialComparisonChart(
                        revenue = pnl.salesRevenue,
                        cogs = pnl.cogs,
                        expenses = pnl.operatingExpenses + pnl.payrollExpenses,
                        netProfit = pnl.netProfit,
                        currencyFormatter = { InventoryScienceEngine.formatCompactMoney(it, currency) }
                    )
                }
            }
        }

        // Predictive Inventory Alerts
        item {
            SectionHeader(
                title = "Predictive Reorder Alerts",
                subtitle = "ROP = (Avg Daily Sales × Lead Time) + Safety Stock",
                trailing = {
                    StatusPill(
                        label = "${lowStockAlerts.size} Alerts",
                        tone = if (lowStockAlerts.isEmpty()) StatusTone.EMERALD else StatusTone.AMBER
                    )
                }
            )
        }

        if (lowStockAlerts.isEmpty()) {
            item {
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "All SKUs are currently above their scientific Reorder Point.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Emerald400
                    )
                }
            }
        } else {
            items(lowStockAlerts, key = { it.first.id }) { (product, analysis) ->
                EnterpriseCard(
                    onClick = { onNavigate(ErpModule.INVENTORY) },
                    borderColor = if (analysis.status == StockStatus.OUT_OF_STOCK) Rose400.copy(alpha = 0.5f) else Amber400.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (analysis.status == StockStatus.OUT_OF_STOCK) Rose400 else Amber400,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(product.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${product.sku} • On Hand: ${product.quantityOnHand} | ROP: ${analysis.reorderPoint} | EOQ: ${analysis.eoq}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            label = if (analysis.status == StockStatus.OUT_OF_STOCK) "OUT" else "REORDER",
                            tone = if (analysis.status == StockStatus.OUT_OF_STOCK) StatusTone.ROSE else StatusTone.AMBER
                        )
                    }
                }
            }
        }

        // Upcoming Bookings
        item {
            SectionHeader(
                title = "Today's & Upcoming Bookings",
                subtitle = "Click any booking to open Scheduler"
            )
        }

        if (activeBookings.isEmpty()) {
            item {
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No active bookings in this branch.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(activeBookings.take(6), key = { it.id }) { bk ->
                        val timeText = SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(bk.startEpochMs))
                        EnterpriseCard(
                            onClick = { onNavigate(ErpModule.BOOKINGS) },
                            modifier = Modifier.width(260.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(timeText, style = MaterialTheme.typography.labelMedium, color = Cyan400)
                                StatusPill(
                                    label = bk.status,
                                    tone = if (bk.status == "CONFIRMED") StatusTone.EMERALD else StatusTone.AMBER
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(bk.serviceName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(
                                "${bk.customerName} • ${bk.resourceName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${bk.staffName} • ${InventoryScienceEngine.formatMoney(bk.fee, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald400
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialComparisonChart(
    revenue: Double,
    cogs: Double,
    expenses: Double,
    netProfit: Double,
    currencyFormatter: (Double) -> String
) {
    val maxVal = max(1.0, listOf(revenue, cogs, expenses, kotlin.math.abs(netProfit)).maxOrNull() ?: 1.0)
    val bars = listOf(
        Triple("Revenue", revenue, Emerald500),
        Triple("COGS", cogs, Amber400),
        Triple("OpEx + Pay", expenses, Rose400),
        Triple("Net Profit", netProfit.coerceAtLeast(0.0), Cyan400)
    )
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barCount = bars.size
                val slotWidth = size.width / barCount
                val barWidth = slotWidth * 0.46f
                val baselineY = size.height - 8.dp.toPx()

                // Baseline
                drawLine(
                    color = Slate700,
                    start = Offset(0f, baselineY),
                    end = Offset(size.width, baselineY),
                    strokeWidth = 1.dp.toPx()
                )

                bars.forEachIndexed { idx, (_, amount, color) ->
                    val ratio = (amount / maxVal).toFloat().coerceIn(0f, 1f)
                    val barHeight = (baselineY - 8.dp.toPx()) * ratio
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = baselineY - barHeight
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { (label, amount, color) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        currencyFormatter(amount),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = color
                    )
                }
            }
        }
    }
}
