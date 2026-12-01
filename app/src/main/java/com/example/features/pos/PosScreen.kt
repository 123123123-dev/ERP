package com.example.features.pos

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.viewmodel.ErpWorkspaceData

@Composable
fun PosScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    cart: Map<String, Long>,
    lastReceipt: Invoice?,
    isBusy: Boolean,
    onAddToCart: (Product) -> Unit,
    onDecrementFromCart: (String) -> Unit,
    onClearCart: () -> Unit,
    onClearReceipt: () -> Unit,
    onCheckout: (
        branchId: String,
        customer: Customer,
        discountAmount: Double,
        paymentMethod: String,
        cashAmount: Double,
        cardAmount: Double,
        bankAmount: Double
    ) -> Unit
) {
    val context = LocalContext.current
    val currency = data.currencyCode
    val activeBranch = data.settings.activeBranchId
    val perms = remember(role) { RbacPermissions.forRole(role) }

    var barcodeQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showCheckoutDialog by remember { mutableStateOf(false) }

    val branchProducts = remember(data.products, activeBranch) {
        if (activeBranch == "ALL") data.products else data.products.filter { it.branchId == activeBranch }
    }
    val categories = remember(branchProducts) {
        listOf("ALL") + branchProducts.map { it.category }.distinct().sorted()
    }
    val filteredProducts = remember(branchProducts, barcodeQuery, selectedCategory) {
        val q = barcodeQuery.trim().lowercase()
        branchProducts.filter { p ->
            val catOk = selectedCategory == "ALL" || p.category == selectedCategory
            val qOk = q.isEmpty() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q) || p.barcode.lowercase().contains(q)
            catOk && qOk
        }
    }

    val productsById = remember(data.products) { data.products.associateBy { it.id } }
    val cartCount = cart.values.sum()
    val cartSubtotal = cart.entries.sumOf { (id, qty) -> (productsById[id]?.unitPrice ?: 0.0) * qty }

    fun tryBarcodeScanAdd() {
        val q = barcodeQuery.trim()
        if (q.isEmpty()) return
        val exact = branchProducts.firstOrNull {
            it.barcode.equals(q, ignoreCase = true) || it.sku.equals(q, ignoreCase = true)
        }
        if (exact != null) {
            onAddToCart(exact)
            barcodeQuery = ""
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Barcode & Search Header
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = barcodeQuery,
                    onValueChange = { barcodeQuery = it },
                    placeholder = { Text("Scan Barcode / SKU / Product name…") },
                    leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = "Barcode", tint = Emerald400) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { tryBarcodeScanAdd() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pos_barcode_input")
                )
                Button(
                    onClick = { tryBarcodeScanAdd() },
                    colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = Emerald400),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Match")
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        // Product Grid/List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredProducts, key = { it.id }) { product ->
                val inCartQty = cart[product.id] ?: 0L
                val outOfStock = product.quantityOnHand <= 0L
                EnterpriseCard(
                    borderColor = if (inCartQty > 0) Emerald500 else Slate800,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(product.sku, style = MaterialTheme.typography.labelMedium, color = Emerald400)
                                StatusPill(
                                    label = if (outOfStock) "OUT" else "${product.quantityOnHand} in stock",
                                    tone = when {
                                        outOfStock -> StatusTone.ROSE
                                        product.quantityOnHand <= 5 -> StatusTone.AMBER
                                        else -> StatusTone.EMERALD
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(product.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Barcode: ${product.barcode} • ${data.branchName(product.branchId)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = InventoryScienceEngine.formatMoney(product.unitPrice, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (inCartQty > 0) {
                                IconButton(
                                    onClick = { onDecrementFromCart(product.id) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = Rose400)
                                }
                                Text(
                                    text = "$inCartQty",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                            Button(
                                onClick = { onAddToCart(product) },
                                enabled = !outOfStock,
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("pos_add_${product.sku}")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add to cart", modifier = Modifier.size(18.dp))
                                if (inCartQty == 0L) {
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sticky Cart Bar
        Surface(
            color = Slate850,
            border = BorderStroke(1.dp, Slate800),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "$cartCount item(s) • Subtotal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        InventoryScienceEngine.formatMoney(cartSubtotal, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = Emerald400
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cartCount > 0) {
                        IconButton(onClick = onClearCart, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear cart", tint = Rose400)
                        }
                    }
                    Button(
                        onClick = { showCheckoutDialog = true },
                        enabled = cartCount > 0 && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pos_checkout_button")
                    ) {
                        Icon(Icons.Default.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Checkout", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showCheckoutDialog && data.customers.isNotEmpty()) {
        PosCheckoutDialog(
            data = data,
            cart = cart,
            productsById = productsById,
            canApplyHighDiscount = perms.canApplyHighDiscount,
            onDismiss = { showCheckoutDialog = false },
            onConfirm = { branchId, customer, discount, method, cashAmt, cardAmt, bankAmt ->
                showCheckoutDialog = false
                onCheckout(branchId, customer, discount, method, cashAmt, cardAmt, bankAmt)
            }
        )
    }

    if (lastReceipt != null) {
        ThermalReceiptDialog(
            invoice = lastReceipt,
            companyName = data.settings.companyName,
            branchName = data.branchName(lastReceipt.branchId),
            currency = data.currencyCode,
            onPrint = {
                val html = PrintDocumentHelper.buildThermalReceiptHtml(
                    invoice = lastReceipt,
                    companyName = data.settings.companyName,
                    branchName = data.branchName(lastReceipt.branchId),
                    currency = data.currencyCode
                )
                PrintDocumentHelper.printHtmlDocument(context, "Receipt_${lastReceipt.invoiceNumber}", html, isThermal80mm = true)
            },
            onDismiss = onClearReceipt
        )
    }
}

@Composable
private fun PosCheckoutDialog(
    data: ErpWorkspaceData,
    cart: Map<String, Long>,
    productsById: Map<String, Product>,
    canApplyHighDiscount: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        branchId: String,
        customer: Customer,
        discountAmount: Double,
        paymentMethod: String,
        cashAmount: Double,
        cardAmount: Double,
        bankAmount: Double
    ) -> Unit
) {
    val currency = data.currencyCode
    val subtotal = cart.entries.sumOf { (id, qty) -> (productsById[id]?.unitPrice ?: 0.0) * qty }
    val taxRate = data.settings.defaultTaxRate

    var selectedCustomer by remember { mutableStateOf(data.customers.first()) }
    var discountInput by remember { mutableStateOf("0") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    var cashInput by remember { mutableStateOf("") }
    var cardInput by remember { mutableStateOf("") }
    var bankInput by remember { mutableStateOf("") }

    val rawDiscount = discountInput.toDoubleOrNull() ?: 0.0
    val maxDiscount = if (canApplyHighDiscount) subtotal else subtotal * 0.10
    val discount = rawDiscount.coerceIn(0.0, maxDiscount)
    val taxAmount = ((subtotal - discount).coerceAtLeast(0.0)) * (taxRate / 100.0)
    val grandTotal = (subtotal - discount).coerceAtLeast(0.0) + taxAmount

    val effectiveBranchId = if (data.settings.activeBranchId == "ALL") {
        data.branches.firstOrNull()?.id ?: "br_hq"
    } else data.settings.activeBranchId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("POS Split-Tender Checkout") },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("Customer", style = MaterialTheme.typography.labelMedium, color = Emerald400)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(data.customers) { c ->
                            FilterChip(
                                selected = selectedCustomer.id == c.id,
                                onClick = { selectedCustomer = c },
                                label = { Text(c.name.take(18)) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { discountInput = it },
                        label = {
                            Text(if (canApplyHighDiscount) "Discount (Base PKR)" else "Discount (Max 10% for Cashier)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Payment Method", style = MaterialTheme.typography.labelMedium, color = Emerald400)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("CASH", "CARD", "BANK_TRANSFER", "SPLIT", "CREDIT")) { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method) }
                            )
                        }
                    }
                }
                if (paymentMethod == "SPLIT") {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = cashInput,
                                onValueChange = { cashInput = it },
                                label = { Text("Cash Tender") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = cardInput,
                                onValueChange = { cardInput = it },
                                label = { Text("Card Tender") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = bankInput,
                                onValueChange = { bankInput = it },
                                label = { Text("Bank Transfer Tender") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal")
                        Text(InventoryScienceEngine.formatMoney(subtotal, currency))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Discount")
                        Text("-${InventoryScienceEngine.formatMoney(discount, currency)}", color = Amber400)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tax ($taxRate%)")
                        Text(InventoryScienceEngine.formatMoney(taxAmount, currency))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grand Total", fontWeight = FontWeight.Bold)
                        Text(
                            InventoryScienceEngine.formatMoney(grandTotal, currency),
                            fontWeight = FontWeight.Bold,
                            color = Emerald400
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cashVal = if (paymentMethod == "SPLIT") cashInput.toDoubleOrNull() ?: 0.0 else grandTotal
                    val cardVal = if (paymentMethod == "SPLIT") cardInput.toDoubleOrNull() ?: 0.0 else grandTotal
                    val bankVal = if (paymentMethod == "SPLIT") bankInput.toDoubleOrNull() ?: 0.0 else grandTotal
                    onConfirm(
                        effectiveBranchId,
                        selectedCustomer,
                        discount,
                        paymentMethod,
                        cashVal,
                        cardVal,
                        bankVal
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                modifier = Modifier.testTag("confirm_pos_sale_button")
            ) {
                Text("Complete & Post Ledger", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ThermalReceiptDialog(
    invoice: Invoice,
    companyName: String,
    branchName: String,
    currency: com.example.types.CurrencyCode,
    onPrint: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("80mm POS Thermal Receipt") },
        text = {
            Surface(
                color = Color(0xFFF8FAFC),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(companyName, style = MaterialTheme.typography.titleMedium, color = Color(0xFF0F172A))
                    Text(branchName, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
                    Text("Receipt #${invoice.invoiceNumber}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF0F172A))
                    HorizontalDivider(color = Color(0xFFCBD5E1))
                    invoice.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.quantity}x ${item.name.take(20)}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF0F172A))
                            Text(InventoryScienceEngine.formatMoney(item.lineTotal, currency), style = MaterialTheme.typography.bodySmall, color = Color(0xFF0F172A))
                        }
                    }
                    HorizontalDivider(color = Color(0xFFCBD5E1))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOTAL (${invoice.paymentMethod})", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                        Text(InventoryScienceEngine.formatMoney(invoice.totalAmount, currency), fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                    }
                    Text("Double-Entry Journal Posted ✓", style = MaterialTheme.typography.labelSmall, color = Color(0xFF059669))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPrint,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
            ) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Print 80mm")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
