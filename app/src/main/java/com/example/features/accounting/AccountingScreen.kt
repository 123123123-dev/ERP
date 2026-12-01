package com.example.features.accounting

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.accounting.DoubleEntryEngine
import com.example.lib.backup.SystemBackupManager
import com.example.lib.math.InventoryScienceEngine
import com.example.lib.print.PrintDocumentHelper
import com.example.types.RbacPermissions
import com.example.types.UserRole
import com.example.ui.components.EnterpriseCard
import com.example.ui.components.RbacLockedBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.Amber400
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.viewmodel.ErpWorkspaceData
import java.util.Locale

@Composable
fun AccountingScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    onRecordExpense: (category: String, branchId: String, description: String, amount: Double, account: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = data.currencyCode
    val activeBranch = data.settings.activeBranchId
    val perms = remember(role) { RbacPermissions.forRole(role) }

    if (!perms.canViewAccountingLedger) {
        Column(modifier = Modifier.padding(16.dp)) {
            RbacLockedBanner(role, "Double-Entry Accounting & P&L", "Owner or Accountant")
        }
        return
    }

    var tabIndex by remember { mutableIntStateOf(0) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val scopedLedger = remember(data.ledgerEntries, activeBranch) {
        if (activeBranch == "ALL") data.ledgerEntries else data.ledgerEntries.filter { it.branchId == activeBranch }
    }
    val scopedExpenses = remember(data.expenses, activeBranch) {
        if (activeBranch == "ALL") data.expenses else data.expenses.filter { it.branchId == activeBranch }
    }

    val trialBalance = remember(scopedLedger) { DoubleEntryEngine.computeTrialBalance(scopedLedger) }
    val pnl = remember(scopedLedger) { DoubleEntryEngine.computeProfitAndLoss(scopedLedger) }
    val balanceSheet = remember(scopedLedger) { DoubleEntryEngine.computeBalanceSheet(scopedLedger) }
    val totalDebits = remember(trialBalance) { trialBalance.sumOf { it.totalDebit } }
    val totalCredits = remember(trialBalance) { trialBalance.sumOf { it.totalCredit } }
    val balanced = remember(scopedLedger) { DoubleEntryEngine.isBalanced(scopedLedger) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Ledger") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Trial Bal") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("P&L / BS") })
            Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("Expenses") })
        }

        when (tabIndex) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = if (balanced) "LEDGER BALANCED ✓" else "UNBALANCED",
                        tone = if (balanced) StatusTone.EMERALD else StatusTone.ROSE
                    )
                    OutlinedButton(
                        onClick = {
                            val csv = SystemBackupManager.exportLedgerCsv(scopedLedger)
                            PrintDocumentHelper.copyToClipboard(context, "NexusCore Ledger CSV", csv)
                            onShowMessage("General Ledger CSV (${scopedLedger.size} lines) copied")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export CSV")
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(scopedLedger, key = { it.id }) { le ->
                        EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${le.accountCode} • ${le.accountName}", style = MaterialTheme.typography.titleSmall)
                                StatusPill(le.referenceType, StatusTone.CYAN)
                            }
                            Text(le.memo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(le.entryNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (le.debit > 0) {
                                    Text("DR ${InventoryScienceEngine.formatMoney(le.debit, currency)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = Emerald400)
                                } else {
                                    Text("CR ${InventoryScienceEngine.formatMoney(le.credit, currency)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = Amber400)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Total Debits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(InventoryScienceEngine.formatMoney(totalDebits, currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), color = Emerald400)
                                }
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = if (balanced) Emerald400 else Rose400)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Total Credits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(InventoryScienceEngine.formatMoney(totalCredits, currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), color = Amber400)
                                }
                            }
                        }
                    }
                    items(trialBalance, key = { it.accountCode }) { row ->
                        EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${row.accountCode} • ${row.accountName}", style = MaterialTheme.typography.titleSmall)
                                    Text(row.accountType, style = MaterialTheme.typography.labelSmall, color = Cyan400)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("DR: ${InventoryScienceEngine.formatCompactMoney(row.totalDebit, currency)}", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                                    Text("CR: ${InventoryScienceEngine.formatCompactMoney(row.totalCredit, currency)}", style = MaterialTheme.typography.labelSmall, color = Amber400)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Profit & Loss Statement (Income Statement)", style = MaterialTheme.typography.titleMedium, color = Emerald400)
                            Spacer(Modifier.height(10.dp))
                            StatementRow("Sales Revenue", InventoryScienceEngine.formatMoney(pnl.salesRevenue, currency), Emerald400)
                            StatementRow("Cost of Goods Sold (COGS)", "-${InventoryScienceEngine.formatMoney(pnl.cogs, currency)}", Amber400)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            StatementRow("Gross Profit (${String.format(Locale.US, "%.1f", pnl.grossMarginPercent)}%)", InventoryScienceEngine.formatMoney(pnl.grossProfit, currency), Cyan400)
                            StatementRow("Operating Expenses", "-${InventoryScienceEngine.formatMoney(pnl.operatingExpenses, currency)}", Rose400)
                            StatementRow("Payroll & Commissions", "-${InventoryScienceEngine.formatMoney(pnl.payrollExpenses, currency)}", Rose400)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            StatementRow("Net Operating Profit", InventoryScienceEngine.formatMoney(pnl.netProfit, currency), if (pnl.netProfit >= 0) Emerald400 else Rose400, bold = true)
                        }
                    }
                    item {
                        EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Balance Sheet & FBR/GST Tax Summary", style = MaterialTheme.typography.titleMedium, color = Cyan400)
                            Spacer(Modifier.height(10.dp))
                            StatementRow("Cash & Bank Settlement", InventoryScienceEngine.formatMoney(balanceSheet.cashAndBank, currency), MaterialTheme.colorScheme.onSurface)
                            StatementRow("Accounts Receivable", InventoryScienceEngine.formatMoney(balanceSheet.accountsReceivable, currency), MaterialTheme.colorScheme.onSurface)
                            StatementRow("Inventory Asset", InventoryScienceEngine.formatMoney(balanceSheet.inventoryAsset, currency), MaterialTheme.colorScheme.onSurface)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            StatementRow("Total Assets", InventoryScienceEngine.formatMoney(balanceSheet.totalAssets, currency), Emerald400, bold = true)
                            Spacer(Modifier.height(8.dp))
                            StatementRow("Accounts Payable", InventoryScienceEngine.formatMoney(balanceSheet.accountsPayable, currency), Amber400)
                            StatementRow("GST / FBR Tax Payable", InventoryScienceEngine.formatMoney(balanceSheet.taxPayable, currency), Amber400)
                            StatementRow("Total Liabilities", InventoryScienceEngine.formatMoney(balanceSheet.totalLiabilities, currency), Rose400)
                            StatementRow("Implied Net Equity", InventoryScienceEngine.formatMoney(balanceSheet.impliedEquity, currency), Cyan400, bold = true)
                        }
                    }
                }
            }

            3 -> {
                Column(modifier = Modifier.weight(1f)) {
                    Button(
                        onClick = { showExpenseDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Record Expense Voucher", fontWeight = FontWeight.Bold)
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(scopedExpenses, key = { it.id }) { exp ->
                            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(exp.voucherNumber, style = MaterialTheme.typography.labelMedium, color = Emerald400)
                                            StatusPill(exp.category, StatusTone.AMBER)
                                            StatusPill(exp.paymentAccount, StatusTone.NEUTRAL)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(exp.description, style = MaterialTheme.typography.titleSmall)
                                        Text("${data.branchName(exp.branchId)} • By ${exp.recordedByRole}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        InventoryScienceEngine.formatMoney(exp.amount, currency),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = Rose400
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExpenseDialog) {
        val branchId = if (activeBranch == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else activeBranch
        var category by remember { mutableStateOf("UTILITIES") }
        var description by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        var payAccount by remember { mutableStateOf("BANK") }

        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("Post Expense Voucher") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("RENT", "UTILITIES", "SALARIES", "MARKETING", "SUPPLIES", "LOGISTICS")) { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Voucher Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("BANK", "CASH")) { acc ->
                            FilterChip(selected = payAccount == acc, onClick = { payAccount = acc }, label = { Text("Paid via $acc") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountStr.toDoubleOrNull() ?: 0.0
                        if (description.isNotBlank() && amt > 0.0) {
                            onRecordExpense(category, branchId, description, amt, payAccount)
                            showExpenseDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Post to Ledger") }
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StatementRow(label: String, value: String, valueColor: Color, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}
