package com.example.features.hr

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
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import com.example.lib.math.InventoryScienceEngine
import com.example.lib.print.PrintDocumentHelper
import com.example.types.PayrollSlip
import com.example.types.RbacPermissions
import com.example.types.StaffMember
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
import com.example.viewmodel.ErpWorkspaceData

@Composable
fun HrPayrollScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    onAddStaff: (StaffMember) -> Unit,
    onGeneratePayroll: (StaffMember, String, Double, Boolean) -> Unit,
    onSettleSlip: (PayrollSlip) -> Unit
) {
    val context = LocalContext.current
    val currency = data.currencyCode
    val perms = remember(role) { RbacPermissions.forRole(role) }

    if (!perms.canManageStaffAndPayroll) {
        Column(modifier = Modifier.padding(16.dp)) {
            RbacLockedBanner(role, "HR Directory & Payroll", "Owner, Branch Manager, or Accountant")
        }
        return
    }

    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddStaff by remember { mutableStateOf(false) }
    var payrollTarget by remember { mutableStateOf<StaffMember?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Staff (${data.staff.size})") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Salary Slips (${data.payrollSlips.size})") })
        }

        if (tabIndex == 0) {
            Button(
                onClick = { showAddStaff = true },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Onboard Staff Member", fontWeight = FontWeight.Bold)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(data.staff, key = { it.id }) { s ->
                    val estCommission = s.totalSalesGenerated * (s.commissionRate / 100.0)
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.fullName, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(s.role, StatusTone.CYAN)
                                }
                                Text(
                                    "${data.branchName(s.branchId)} • ${s.email}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(if (s.active) "ACTIVE" else "INACTIVE", if (s.active) StatusTone.EMERALD else StatusTone.ROSE)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Base Salary", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(InventoryScienceEngine.formatMoney(s.baseSalary, currency), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Commission (${s.commissionRate}%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(InventoryScienceEngine.formatMoney(estCommission, currency), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily), color = Emerald400)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { payrollTarget = s },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = Emerald400)
                            Spacer(Modifier.width(6.dp))
                            Text("Run Monthly Payroll Slip")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(data.payrollSlips, key = { it.id }) { slip ->
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(slip.slipNumber, style = MaterialTheme.typography.labelMedium, color = Emerald400)
                                    StatusPill(slip.status, if (slip.status == "PAID") StatusTone.EMERALD else StatusTone.AMBER)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("${slip.staffName} (${slip.periodLabel})", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Base: ${InventoryScienceEngine.formatCompactMoney(slip.baseSalary, currency)} + Comm: ${InventoryScienceEngine.formatCompactMoney(slip.commissionAmount, currency)} - Ded: ${InventoryScienceEngine.formatCompactMoney(slip.deductions, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                InventoryScienceEngine.formatMoney(slip.netPay, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = Emerald400
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val html = PrintDocumentHelper.buildPayrollSlipHtml(slip, data.settings.companyName, currency)
                                    PrintDocumentHelper.printHtmlDocument(context, "SalarySlip_${slip.slipNumber}", html)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print Slip")
                            }
                            if (slip.status != "PAID") {
                                Button(
                                    onClick = { onSettleSlip(slip) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Pay & Post Ledger") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (payrollTarget != null) {
        val target = payrollTarget!!
        var period by remember { mutableStateOf("Dec 2026") }
        var deductions by remember { mutableStateOf("0") }
        var payNow by remember { mutableStateOf(true) }
        val comm = target.totalSalesGenerated * (target.commissionRate / 100.0)
        val net = (target.baseSalary + comm - (deductions.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)

        AlertDialog(
            onDismissRequest = { payrollTarget = null },
            title = { Text("Generate Slip — ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Pay Period") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = deductions,
                        onValueChange = { deductions = it },
                        label = { Text("Tax / Loan Deductions (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Commission (${target.commissionRate}%): ${InventoryScienceEngine.formatMoney(comm, currency)}", color = Cyan400)
                    Text("Net Pay: ${InventoryScienceEngine.formatMoney(net, currency)}", fontWeight = FontWeight.Bold, color = Emerald400)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = payNow, onCheckedChange = { payNow = it })
                        Text("Disburse & post to General Ledger immediately", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGeneratePayroll(target, period, deductions.toDoubleOrNull() ?: 0.0, payNow)
                        payrollTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Generate") }
            },
            dismissButton = { TextButton(onClick = { payrollTarget = null }) { Text("Cancel") } }
        )
    }

    if (showAddStaff) {
        val branchId = if (data.settings.activeBranchId == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else data.settings.activeBranchId
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var staffRole by remember { mutableStateOf("CASHIER") }
        var salary by remember { mutableStateOf("75000") }
        var commRate by remember { mutableStateOf("2.5") }

        AlertDialog(
            onDismissRequest = { showAddStaff = false },
            title = { Text("Onboard Employee") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Work Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UserRole.entries.map { it.name }) { r ->
                            FilterChip(selected = staffRole == r, onClick = { staffRole = r }, label = { Text(r) })
                        }
                    }
                    OutlinedTextField(
                        value = salary,
                        onValueChange = { salary = it },
                        label = { Text("Monthly Base Salary (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = commRate,
                        onValueChange = { commRate = it },
                        label = { Text("Sales Commission %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddStaff(
                                StaffMember(
                                    fullName = name.trim(),
                                    role = staffRole,
                                    branchId = branchId,
                                    email = email.trim(),
                                    baseSalary = (salary.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                    commissionRate = (commRate.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0)
                                )
                            )
                            showAddStaff = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Save Staff") }
            },
            dismissButton = { TextButton(onClick = { showAddStaff = false }) { Text("Cancel") } }
        )
    }
}
