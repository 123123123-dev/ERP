package com.example.features.inventory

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.math.ExpiryRisk
import com.example.lib.math.InventoryScienceEngine
import com.example.types.Product
import com.example.types.RbacPermissions
import com.example.types.StockStatus
import com.example.types.UserRole
import com.example.ui.components.BarcodeStrip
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
import java.util.Locale

@Composable
fun InventoryScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    onAddProduct: (Product) -> Unit,
    onAdjustStock: (Product, Long, Double?, String) -> Unit
) {
    val activeBranch = data.settings.activeBranchId
    val currency = data.currencyCode
    val perms = remember(role) { RbacPermissions.forRole(role) }

    var filterMode by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var adjustingProduct by remember { mutableStateOf<Product?>(null) }
    var barcodePreviewProduct by remember { mutableStateOf<Product?>(null) }

    val scopedProducts = remember(data.products, activeBranch) {
        if (activeBranch == "ALL") data.products else data.products.filter { it.branchId == activeBranch }
    }

    val analyzed = remember(scopedProducts, filterMode, searchQuery) {
        val q = searchQuery.trim().lowercase()
        scopedProducts
            .map { it to InventoryScienceEngine.analyzeProduct(it) }
            .filter { (p, a) ->
                val matchesSearch = q.isEmpty() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q) || p.barcode.contains(q)
                val matchesFilter = when (filterMode) {
                    "REORDER" -> a.status == StockStatus.REORDER_NOW
                    "OUT" -> a.status == StockStatus.OUT_OF_STOCK
                    "EXPIRY" -> a.expiryRisk == ExpiryRisk.EXPIRING_SOON || a.expiryRisk == ExpiryRisk.EXPIRED
                    "OPTIMAL" -> a.status == StockStatus.OPTIMAL
                    else -> true
                }
                matchesSearch && matchesFilter
            }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (perms.canEditInventoryAndPrices) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = Emerald500,
                    contentColor = Color(0xFF022C22),
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add SKU")
                }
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
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter by SKU, barcode, or product name…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ALL", "OPTIMAL", "REORDER", "OUT", "EXPIRY")) { mode ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text(mode) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(analyzed, key = { it.first.id }) { (product, analysis) ->
                    val statusTone = when (analysis.status) {
                        StockStatus.OPTIMAL -> StatusTone.EMERALD
                        StockStatus.REORDER_NOW -> StatusTone.AMBER
                        StockStatus.OUT_OF_STOCK -> StatusTone.ROSE
                    }
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(product.sku, style = MaterialTheme.typography.labelMedium, color = Emerald400)
                                    StatusPill(analysis.status.name, statusTone)
                                    if (analysis.expiryRisk == ExpiryRisk.EXPIRING_SOON || analysis.expiryRisk == ExpiryRisk.EXPIRED) {
                                        StatusPill(analysis.expiryRisk.label, StatusTone.ROSE)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(product.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${data.branchName(product.branchId)} • Batch ${product.batchNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = { barcodePreviewProduct = product }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "View Barcode", tint = Cyan400)
                                }
                                if (perms.canEditInventoryAndPrices) {
                                    IconButton(
                                        onClick = { adjustingProduct = product },
                                        modifier = Modifier.testTag("adjust_stock_${product.sku}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Adjust Stock", tint = Emerald400)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricMini("On Hand", "${product.quantityOnHand}", Emerald400)
                            MetricMini("ROP", "${analysis.reorderPoint}", Amber400)
                            MetricMini("EOQ", "${analysis.eoq}", Cyan400)
                            MetricMini("Days Left", if (analysis.daysRemaining >= 900) "∞" else String.format(Locale.US, "%.1fd", analysis.daysRemaining), MaterialTheme.colorScheme.onSurface)
                            MetricMini("30d Fcst", "${analysis.forecast30Days}", MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Retail: ${InventoryScienceEngine.formatMoney(product.unitPrice, currency)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (perms.canViewMarginsAndCost) {
                                Text(
                                    text = "Cost Val: ${InventoryScienceEngine.formatCompactMoney(analysis.stockCostValue, currency)} • Profit: ${InventoryScienceEngine.formatCompactMoney(analysis.potentialProfit, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald400
                                )
                            } else {
                                Text(
                                    text = "Cost & margin hidden (${role.label})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Amber400
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (barcodePreviewProduct != null) {
        val p = barcodePreviewProduct!!
        AlertDialog(
            onDismissRequest = { barcodePreviewProduct = null },
            title = { Text("${p.sku} Barcode Label") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                    BarcodeStrip(p.barcode)
                    Text("Batch: ${p.batchNumber}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { barcodePreviewProduct = null }) { Text("Close") }
            }
        )
    }

    if (adjustingProduct != null) {
        AdjustStockDialog(
            product = adjustingProduct!!,
            onDismiss = { adjustingProduct = null },
            onConfirm = { delta, newPrice, reason ->
                val target = adjustingProduct!!
                adjustingProduct = null
                onAdjustStock(target, delta, newPrice, reason)
            }
        )
    }

    if (showAddDialog) {
        AddProductDialog(
            defaultBranchId = if (activeBranch == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else activeBranch,
            onDismiss = { showAddDialog = false },
            onConfirm = { product ->
                showAddDialog = false
                onAddProduct(product)
            }
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun AdjustStockDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (Long, Double?, String) -> Unit
) {
    var deltaStr by remember { mutableStateOf("0") }
    var priceStr by remember { mutableStateOf(product.unitPrice.toLong().toString()) }
    var reason by remember { mutableStateOf("Cycle count adjustment") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock & Price (${product.sku})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current Stock: ${product.quantityOnHand}", style = MaterialTheme.typography.bodyMedium, color = Emerald400)
                OutlinedTextField(
                    value = deltaStr,
                    onValueChange = { deltaStr = it },
                    label = { Text("Quantity Change (+/-)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("Unit Retail Price (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Audit Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val delta = deltaStr.toLongOrNull() ?: 0L
                    val newPrice = priceStr.toDoubleOrNull()
                    onConfirm(delta, newPrice, reason.ifBlank { "Manual adjustment" })
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
            ) {
                Text("Apply & Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddProductDialog(
    defaultBranchId: String,
    onDismiss: () -> Unit,
    onConfirm: (Product) -> Unit
) {
    var sku by remember { mutableStateOf("NC-NEW-${System.currentTimeMillis() % 1000}") }
    var barcode by remember { mutableStateOf("896100${System.currentTimeMillis() % 1000000}") }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("POS Hardware") }
    var qty by remember { mutableStateOf("10") }
    var cost by remember { mutableStateOf("5000") }
    var price by remember { mutableStateOf("8500") }
    var avgDaily by remember { mutableStateOf("1.0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Inventory SKU") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Initial Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost Price (PKR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Unit Retail Price (PKR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = avgDaily, onValueChange = { avgDaily = it }, label = { Text("Avg Daily Sales") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && sku.isNotBlank()) {
                        onConfirm(
                            Product(
                                sku = sku.trim(),
                                barcode = barcode.trim().ifBlank { sku.trim() },
                                name = name.trim(),
                                category = category.trim().ifBlank { "General" },
                                branchId = defaultBranchId,
                                batchNumber = "LOT-26-NEW",
                                expiryEpochMs = 0L,
                                quantityOnHand = (qty.toLongOrNull() ?: 0L).coerceAtLeast(0L),
                                costPrice = (cost.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                unitPrice = (price.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                avgDailySales = (avgDaily.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.0),
                                leadTimeDays = 7L,
                                safetyStock = 3L
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
            ) {
                Text("Create SKU")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
