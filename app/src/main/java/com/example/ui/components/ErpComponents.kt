package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lib.math.InventoryScienceEngine
import com.example.types.Branch
import com.example.types.CurrencyCode
import com.example.types.ErpModule
import com.example.types.UserRole
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber900
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald900
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.ui.theme.Rose900
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.viewmodel.ErpWorkspaceData
import kotlin.math.abs

@Composable
fun EnterpriseCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Slate800,
    containerColor: Color = Slate900,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = cardModifier,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun KpiTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = Emerald400,
    modifier: Modifier = Modifier
) {
    EnterpriseCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    tone: StatusTone = StatusTone.NEUTRAL
) {
    val (bg, fg) = when (tone) {
        StatusTone.EMERALD -> Emerald900.copy(alpha = 0.7f) to Emerald400
        StatusTone.AMBER -> Amber900.copy(alpha = 0.7f) to Amber400
        StatusTone.ROSE -> Rose900.copy(alpha = 0.7f) to Rose400
        StatusTone.CYAN -> Slate800 to Cyan400
        StatusTone.NEUTRAL -> Slate800 to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

enum class StatusTone {
    EMERALD, AMBER, ROSE, CYAN, NEUTRAL
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun RbacLockedBanner(
    role: UserRole,
    featureName: String,
    requiredRoles: String
) {
    EnterpriseCard(
        borderColor = Amber400.copy(alpha = 0.45f),
        containerColor = Slate850,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = Amber900.copy(alpha = 0.6f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Lock, contentDescription = "Restricted", tint = Amber400)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "$featureName Restricted (${role.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = Amber400
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Requires $requiredRoles role. Switch role from the top bar to test permissions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BarcodeStrip(
    code: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(Color.White, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val chars = code.ifBlank { "8961001001" }
            val bars = 36
            val step = size.width / bars
            for (i in 0 until bars) {
                val c = chars[i % chars.length].code
                val barFactor = ((abs(c * (i + 3)) % 3) + 1) / 3f
                if ((c + i) % 2 == 0 || i == 0 || i == bars - 1) {
                    drawRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(i * step, 0f),
                        size = Size((step * 0.72f * barFactor).coerceAtLeast(1.5f), size.height)
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BranchSwitcherDialog(
    branches: List<Branch>,
    activeBranchId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Active Branch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BranchOptionRow(
                    title = "All Branches (Consolidated)",
                    subtitle = "Global inventory, sales & ledger totals",
                    selected = activeBranchId == "ALL",
                    onClick = { onSelect("ALL"); onDismiss() }
                )
                branches.forEach { b ->
                    BranchOptionRow(
                        title = "${b.code} • ${b.name}",
                        subtitle = "${b.city} — ${b.address}",
                        selected = activeBranchId == b.id,
                        onClick = { onSelect(b.id); onDismiss() }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun BranchOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) Emerald900.copy(alpha = 0.5f) else Slate850,
        border = BorderStroke(1.dp, if (selected) Emerald500 else Slate700),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.AccountTree,
                contentDescription = null,
                tint = if (selected) Emerald400 else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = Emerald400, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun RoleSwitcherDialog(
    activeRole: UserRole,
    onSelect: (UserRole) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live RBAC Role Simulator") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val descriptions = mapOf(
                    UserRole.OWNER to "Full access: margins, ledgers, settings, payroll & deletions",
                    UserRole.BRANCH_MANAGER to "Operations, POS, inventory, PO/GRN, staff (no accounting ledger)",
                    UserRole.ACCOUNTANT to "Double-entry ledger, P&L, expenses, payroll (no POS price edits)",
                    UserRole.CASHIER to "POS checkout & bookings only (margins & ledgers hidden)"
                )
                UserRole.entries.forEach { role ->
                    val selected = role == activeRole
                    Surface(
                        color = if (selected) Emerald900.copy(alpha = 0.5f) else Slate850,
                        border = BorderStroke(1.dp, if (selected) Emerald500 else Slate700),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(role); onDismiss() }
                            .testTag("role_option_${role.name.lowercase()}")
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (selected) Emerald400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${role.label} [${role.badgeCode}]", style = MaterialTheme.typography.titleSmall)
                                Text(descriptions[role].orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = Emerald400, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun GlobalCommandPaletteDialog(
    data: ErpWorkspaceData,
    currency: CurrencyCode,
    onNavigate: (ErpModule) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val matchedModules = ErpModule.entries.filter {
        q.isEmpty() || it.title.lowercase().contains(q) || it.shortLabel.lowercase().contains(q)
    }
    val matchedProducts = if (q.length >= 2) {
        data.products.filter {
            it.name.lowercase().contains(q) || it.sku.lowercase().contains(q) || it.barcode.contains(q)
        }.take(5)
    } else emptyList()
    val matchedCustomers = if (q.length >= 2) {
        data.customers.filter {
            it.name.lowercase().contains(q) || it.phone.contains(q)
        }.take(4)
    } else emptyList()
    val matchedInvoices = if (q.length >= 2) {
        data.invoices.filter {
            it.invoiceNumber.lowercase().contains(q) || it.customerName.lowercase().contains(q)
        }.take(4)
    } else emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Emerald400)
                Spacer(Modifier.width(8.dp))
                Text("Command Palette", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Jump to module, SKU, customer, invoice…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_search_input")
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (matchedProducts.isNotEmpty()) {
                        item { Text("INVENTORY SKUS", style = MaterialTheme.typography.labelSmall, color = Emerald400) }
                        items(matchedProducts) { p ->
                            CommandRow("${p.sku} • ${p.name}", "Qty: ${p.quantityOnHand} • ${InventoryScienceEngine.formatMoney(p.unitPrice, currency)}") {
                                onNavigate(ErpModule.INVENTORY); onDismiss()
                            }
                        }
                    }
                    if (matchedCustomers.isNotEmpty()) {
                        item { Text("CUSTOMERS", style = MaterialTheme.typography.labelSmall, color = Cyan400) }
                        items(matchedCustomers) { c ->
                            CommandRow(c.name, "${c.segment} • Balance: ${InventoryScienceEngine.formatMoney(c.outstandingBalance, currency)}") {
                                onNavigate(ErpModule.CRM); onDismiss()
                            }
                        }
                    }
                    if (matchedInvoices.isNotEmpty()) {
                        item { Text("INVOICES", style = MaterialTheme.typography.labelSmall, color = Amber400) }
                        items(matchedInvoices) { inv ->
                            CommandRow("${inv.invoiceNumber} • ${inv.customerName}", "${inv.status} • ${InventoryScienceEngine.formatMoney(inv.totalAmount, currency)}") {
                                onNavigate(ErpModule.INVOICES); onDismiss()
                            }
                        }
                    }
                    item {
                        if (q.isNotEmpty()) HorizontalDivider(color = Slate800, modifier = Modifier.padding(vertical = 4.dp))
                        Text("MODULES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(matchedModules) { mod ->
                        CommandRow(mod.title, "Open /${mod.route}") {
                            onNavigate(mod); onDismiss()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CommandRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        color = Slate850,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
