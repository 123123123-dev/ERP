package com.example.features.crm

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.math.InventoryScienceEngine
import com.example.types.Customer
import com.example.ui.components.EnterpriseCard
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

@Composable
fun CrmScreen(
    data: ErpWorkspaceData,
    onAddCustomer: (Customer) -> Unit
) {
    val currency = data.currencyCode
    var segmentFilter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(data.customers, segmentFilter, search) {
        val q = search.trim().lowercase()
        data.customers.filter { c ->
            val segOk = segmentFilter == "ALL" || c.segment == segmentFilter
            val qOk = q.isEmpty() || c.name.lowercase().contains(q) || c.phone.contains(q) || c.email.lowercase().contains(q)
            segOk && qOk
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = Emerald500,
                contentColor = Color(0xFF022C22),
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Customer")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search CRM customers by name, phone, email…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ALL", "RETAIL", "WHOLESALE", "VIP", "CORPORATE")) { seg ->
                        FilterChip(selected = segmentFilter == seg, onClick = { segmentFilter = seg }, label = { Text(seg) })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { customer ->
                    val creditRatio = if (customer.creditLimit > 0.0) {
                        (customer.outstandingBalance / customer.creditLimit).toFloat().coerceIn(0f, 1f)
                    } else 0f

                    EnterpriseCard(
                        onClick = { selectedCustomer = customer },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        label = customer.segment,
                                        tone = when (customer.segment) {
                                            "VIP", "CORPORATE" -> StatusTone.EMERALD
                                            "WHOLESALE" -> StatusTone.CYAN
                                            else -> StatusTone.NEUTRAL
                                        }
                                    )
                                }
                                Text(
                                    "${customer.phone} • ${customer.email}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Stars, contentDescription = null, tint = Amber400)
                                Spacer(Modifier.width(4.dp))
                                Text("${customer.loyaltyPoints} pts", style = MaterialTheme.typography.labelMedium, color = Amber400)
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Lifetime Spend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    InventoryScienceEngine.formatMoney(customer.totalSpent, currency),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = Emerald400
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Outstanding / Limit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${InventoryScienceEngine.formatCompactMoney(customer.outstandingBalance, currency)} / ${InventoryScienceEngine.formatCompactMoney(customer.creditLimit, currency)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = if (customer.outstandingBalance > 0) Amber400 else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (customer.creditLimit > 0.0) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { creditRatio },
                                color = if (creditRatio > 0.8f) Rose400 else Emerald500,
                                trackColor = Slate700,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedCustomer != null) {
        val cust = selectedCustomer!!
        val history = data.invoices.filter { it.customerId == cust.id }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text("${cust.name} — History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Loyalty Points: ${cust.loyaltyPoints} • Segment: ${cust.segment}", color = Emerald400)
                    HorizontalDivider()
                    if (history.isEmpty()) {
                        Text("No invoices recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        history.take(6).forEach { inv ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${inv.invoiceNumber} (${inv.status})", style = MaterialTheme.typography.bodySmall)
                                Text(InventoryScienceEngine.formatMoney(inv.totalAmount, currency), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedCustomer = null }) { Text("Close") } }
        )
    }

    if (showAddDialog) {
        val branchId = if (data.settings.activeBranchId == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else data.settings.activeBranchId
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var segment by remember { mutableStateOf("RETAIL") }
        var creditLimit by remember { mutableStateOf("250000") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add CRM Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer / Company Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (WhatsApp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("RETAIL", "WHOLESALE", "VIP", "CORPORATE")) { seg ->
                            FilterChip(selected = segment == seg, onClick = { segment = seg }, label = { Text(seg) })
                        }
                    }
                    OutlinedTextField(
                        value = creditLimit,
                        onValueChange = { creditLimit = it },
                        label = { Text("Credit Limit (PKR)") },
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
                            onAddCustomer(
                                Customer(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    email = email.trim(),
                                    segment = segment,
                                    branchId = branchId,
                                    creditLimit = (creditLimit.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                )
                            )
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Save Customer") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
