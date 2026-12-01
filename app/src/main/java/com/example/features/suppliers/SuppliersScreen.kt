package com.example.features.suppliers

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
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.math.InventoryScienceEngine
import com.example.types.PoLineItem
import com.example.types.Product
import com.example.types.PurchaseOrder
import com.example.types.RbacPermissions
import com.example.types.Supplier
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
fun SuppliersScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    onAddSupplier: (Supplier) -> Unit,
    onCreatePo: (Supplier, String, List<PoLineItem>) -> Unit,
    onReceiveGrn: (PurchaseOrder, Supplier?, Map<String, Product>) -> Unit
) {
    val currency = data.currencyCode
    val perms = remember(role) { RbacPermissions.forRole(role) }
    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddSupplier by remember { mutableStateOf(false) }
    var showCreatePo by remember { mutableStateOf(false) }

    val productsById = remember(data.products) { data.products.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!perms.canManageSuppliersAndGrn) {
            Column(modifier = Modifier.padding(16.dp)) {
                RbacLockedBanner(role, "Procurement, PO & GRN", "Owner, Branch Manager, or Accountant")
            }
            return
        }

        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Purchase Orders & GRN") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Vendors (${data.suppliers.size})") })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showCreatePo = true },
                enabled = data.suppliers.isNotEmpty() && data.products.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Purchase Order")
            }
            OutlinedButton(
                onClick = { showAddSupplier = true },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Vendor")
            }
        }

        if (tabIndex == 0) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(data.purchaseOrders, key = { it.id }) { po ->
                    val tone = when (po.status) {
                        "RECEIVED" -> StatusTone.EMERALD
                        "ORDERED" -> StatusTone.AMBER
                        else -> StatusTone.ROSE
                    }
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(po.poNumber, style = MaterialTheme.typography.labelMedium, color = Emerald400)
                                    StatusPill(po.status, tone)
                                    if (po.grnNumber.isNotBlank()) {
                                        StatusPill(po.grnNumber, StatusTone.CYAN)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(po.supplierName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${data.branchName(po.branchId)} • ${po.items.size} line item(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                InventoryScienceEngine.formatMoney(po.totalCost, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        po.items.forEach { item ->
                            Text(
                                "• ${item.quantity}x ${item.name} @ ${InventoryScienceEngine.formatMoney(item.unitCost, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (po.status == "ORDERED") {
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val sup = data.suppliers.firstOrNull { it.id == po.supplierId }
                                    onReceiveGrn(po, sup, productsById)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Receive GRN (Update Stock, WAC & Ledger)", fontWeight = FontWeight.Bold)
                            }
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
                items(data.suppliers, key = { it.id }) { sup ->
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sup.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${sup.contactPerson} • ${sup.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${sup.category} • Lead Time: ${sup.leadTimeDays}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Cyan400
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Payable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    InventoryScienceEngine.formatMoney(sup.balancePayable, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = if (sup.balancePayable > 0) Amber400 else Emerald400
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSupplier) {
        var name by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Hardware") }
        var leadTime by remember { mutableStateOf("7") }

        AlertDialog(
            onDismissRequest = { showAddSupplier = false },
            title = { Text("Onboard Supplier") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Vendor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Person") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = leadTime,
                        onValueChange = { leadTime = it },
                        label = { Text("Lead Time (Days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddSupplier(
                                Supplier(
                                    name = name.trim(),
                                    contactPerson = contact.trim(),
                                    phone = phone.trim(),
                                    category = category.trim().ifBlank { "General" },
                                    leadTimeDays = (leadTime.toLongOrNull() ?: 7L).coerceIn(0L, 365L)
                                )
                            )
                            showAddSupplier = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Save Vendor") }
            },
            dismissButton = { TextButton(onClick = { showAddSupplier = false }) { Text("Cancel") } }
        )
    }

    if (showCreatePo && data.suppliers.isNotEmpty() && data.products.isNotEmpty()) {
        val branchId = if (data.settings.activeBranchId == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else data.settings.activeBranchId
        var selectedSup by remember { mutableStateOf(data.suppliers.first()) }
        var selectedProd by remember { mutableStateOf(data.products.first()) }
        var qtyStr by remember { mutableStateOf("10") }
        var unitCostStr by remember { mutableStateOf(selectedProd.costPrice.toLong().toString()) }

        AlertDialog(
            onDismissRequest = { showCreatePo = false },
            title = { Text("Create Purchase Order") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Supplier", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(data.suppliers) { s ->
                            FilterChip(selected = selectedSup.id == s.id, onClick = { selectedSup = s }, label = { Text(s.name.take(16)) })
                        }
                    }
                    Text("SKU to Replenish", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(data.products) { p ->
                            FilterChip(
                                selected = selectedProd.id == p.id,
                                onClick = {
                                    selectedProd = p
                                    unitCostStr = p.costPrice.toLong().toString()
                                },
                                label = { Text(p.sku) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Order Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = unitCostStr,
                        onValueChange = { unitCostStr = it },
                        label = { Text("Supplier Unit Cost (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = (qtyStr.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                        val cost = (unitCostStr.toDoubleOrNull() ?: selectedProd.costPrice).coerceAtLeast(0.0)
                        onCreatePo(
                            selectedSup,
                            branchId,
                            listOf(PoLineItem(selectedProd.id, selectedProd.sku, selectedProd.name, qty, cost, qty * cost))
                        )
                        showCreatePo = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Issue PO") }
            },
            dismissButton = { TextButton(onClick = { showCreatePo = false }) { Text("Cancel") } }
        )
    }
}
