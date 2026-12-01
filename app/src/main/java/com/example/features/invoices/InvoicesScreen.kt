package com.example.features.invoices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.math.InventoryScienceEngine
import com.example.lib.print.PrintDocumentHelper
import com.example.types.Customer
import com.example.types.Invoice
import com.example.types.Product
import com.example.types.RbacPermissions
import com.example.types.UserRole
import com.example.ui.components.EnterpriseCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.Amber400
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.viewmodel.ErpWorkspaceData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InvoicesScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    onCreateB2bInvoice: (
        branchId: String,
        customer: Customer,
        items: Map<String, Long>,
        paymentMethod: String,
        paidNow: Double,
        notes: String
    ) -> Unit,
    onRecordPayment: (Invoice, Customer?, Double, String) -> Unit,
    onDeleteInvoice: (Invoice) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = data.currencyCode
    val activeBranch = data.settings.activeBranchId
    val perms = remember(role) { RbacPermissions.forRole(role) }

    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<Invoice?>(null) }
    var whatsappTarget by remember { mutableStateOf<Invoice?>(null) }

    val scopedInvoices = remember(data.invoices, activeBranch, statusFilter) {
        data.invoices
            .filter { activeBranch == "ALL" || it.branchId == activeBranch }
            .filter { statusFilter == "ALL" || it.status == statusFilter }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = Emerald500,
                contentColor = Color(0xFF022C22),
                modifier = Modifier.testTag("new_b2b_invoice_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Tax Invoice")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("ALL", "PAID", "PARTIAL", "UNPAID", "OVERDUE")) { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = { Text(status) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(scopedInvoices, key = { it.id }) { inv ->
                    val balanceDue = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                    val tone = when (inv.status) {
                        "PAID" -> StatusTone.EMERALD
                        "PARTIAL" -> StatusTone.CYAN
                        "OVERDUE" -> StatusTone.ROSE
                        else -> StatusTone.AMBER
                    }
                    val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US)
                        .format(inv.createdAt?.toDate() ?: Date())

                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.labelMedium, color = Emerald400)
                                    StatusPill(inv.status, tone)
                                    StatusPill(inv.invoiceType, StatusTone.NEUTRAL)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(inv.customerName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "$dateStr • ${data.branchName(inv.branchId)} • Tax ${inv.taxRate}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    InventoryScienceEngine.formatMoney(inv.totalAmount, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (balanceDue > 0.01) {
                                    Text(
                                        "Due: ${InventoryScienceEngine.formatMoney(balanceDue, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Amber400
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val html = PrintDocumentHelper.buildA4InvoiceHtml(
                                        invoice = inv,
                                        companyName = data.settings.companyName,
                                        tagline = data.settings.tagline,
                                        branchName = data.branchName(inv.branchId),
                                        currency = currency
                                    )
                                    PrintDocumentHelper.printHtmlDocument(context, "Invoice_${inv.invoiceNumber}", html, isThermal80mm = false)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Default.Print, contentDescription = "A4 PDF", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("A4 PDF", style = MaterialTheme.typography.labelLarge)
                            }

                            if (inv.status != "PAID") {
                                Button(
                                    onClick = { paymentTarget = inv },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Default.Payment, contentDescription = "Pay", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pay", style = MaterialTheme.typography.labelLarge)
                                }

                                OutlinedButton(
                                    onClick = { whatsappTarget = inv },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp), tint = Emerald400)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remind", style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            if (perms.canDeleteInvoices) {
                                IconButton(onClick = { onDeleteInvoice(inv) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Invoice", tint = Rose400)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (paymentTarget != null) {
        val inv = paymentTarget!!
        val remaining = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
        var amountStr by remember { mutableStateOf(remaining.toLong().toString()) }
        var method by remember { mutableStateOf("BANK_TRANSFER") }
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Record Payment — ${inv.invoiceNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Remaining Balance: ${InventoryScienceEngine.formatMoney(remaining, currency)}", color = Amber400)
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Installment Amount (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("BANK_TRANSFER", "CASH", "CARD")) { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountStr.toDoubleOrNull() ?: 0.0
                        val customer = data.customers.firstOrNull { it.id == inv.customerId }
                        paymentTarget = null
                        onRecordPayment(inv, customer, amt, method)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Post Payment") }
            },
            dismissButton = { TextButton(onClick = { paymentTarget = null }) { Text("Cancel") } }
        )
    }

    if (whatsappTarget != null) {
        val inv = whatsappTarget!!
        val msg = remember(inv) {
            PrintDocumentHelper.buildWhatsAppReminderMessage(inv, data.settings.companyName, currency)
        }
        AlertDialog(
            onDismissRequest = { whatsappTarget = null },
            title = { Text("WhatsApp Invoice Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("To: ${inv.customerName} (${inv.customerPhone})", style = MaterialTheme.typography.labelMedium, color = Emerald400)
                    Text(msg, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        PrintDocumentHelper.openWhatsAppReminder(context, inv.customerPhone, msg)
                        whatsappTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open WhatsApp")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    PrintDocumentHelper.copyToClipboard(context, "Invoice Reminder", msg)
                    onShowMessage("Reminder copied to clipboard")
                    whatsappTarget = null
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
            }
        )
    }

    if (showCreateDialog && data.customers.isNotEmpty() && data.products.isNotEmpty()) {
        CreateB2bInvoiceDialog(
            data = data,
            onDismiss = { showCreateDialog = false },
            onConfirm = { branchId, customer, items, method, paidNow, notes ->
                showCreateDialog = false
                onCreateB2bInvoice(branchId, customer, items, method, paidNow, notes)
            }
        )
    }
}

@Composable
private fun CreateB2bInvoiceDialog(
    data: ErpWorkspaceData,
    onDismiss: () -> Unit,
    onConfirm: (String, Customer, Map<String, Long>, String, Double, String) -> Unit
) {
    val availableProducts = data.products.filter { it.quantityOnHand > 0L }
    var selectedCustomer by remember { mutableStateOf(data.customers.first()) }
    var selectedProduct by remember { mutableStateOf(availableProducts.firstOrNull() ?: data.products.first()) }
    var qtyStr by remember { mutableStateOf("1") }
    var method by remember { mutableStateOf("CREDIT") }
    var notes by remember { mutableStateOf("FBR GST Tax Invoice") }
    val branchId = if (data.settings.activeBranchId == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else data.settings.activeBranchId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create B2B/B2C Tax Invoice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Customer", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(data.customers) { c ->
                        FilterChip(selected = selectedCustomer.id == c.id, onClick = { selectedCustomer = c }, label = { Text(c.name.take(15)) })
                    }
                }
                Text("Product", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableProducts) { p ->
                        FilterChip(selected = selectedProduct.id == p.id, onClick = { selectedProduct = p }, label = { Text("${p.sku} (${p.quantityOnHand})") })
                    }
                }
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Terms", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("CREDIT", "BANK_TRANSFER", "CASH")) { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Payment Terms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = (qtyStr.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                    onConfirm(
                        branchId,
                        selectedCustomer,
                        mapOf(selectedProduct.id to qty),
                        method,
                        if (method == "CREDIT") 0.0 else (selectedProduct.unitPrice * qty * (1.0 + data.settings.defaultTaxRate / 100.0)),
                        notes
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
            ) { Text("Issue Tax Invoice") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
