package com.example.features.settings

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.backup.SystemBackupManager
import com.example.lib.print.PrintDocumentHelper
import com.example.types.CurrencyCode
import com.example.types.RbacPermissions
import com.example.types.UserRole
import com.example.ui.components.EnterpriseCard
import com.example.ui.components.RbacLockedBanner
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Rose400
import com.example.viewmodel.ErpWorkspaceData

@Composable
fun SettingsScreen(
    data: ErpWorkspaceData,
    role: UserRole,
    userEmail: String,
    onSaveSettings: (companyName: String, tagline: String, currency: String, taxRate: Double) -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onReseedDemoData: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val perms = remember(role) { RbacPermissions.forRole(role) }

    var companyName by remember(data.settings.companyName) { mutableStateOf(data.settings.companyName) }
    var tagline by remember(data.settings.tagline) { mutableStateOf(data.settings.tagline) }
    var selectedCurrency by remember(data.settings.currency) { mutableStateOf(data.settings.currency) }
    var taxRateStr by remember(data.settings.defaultTaxRate) { mutableStateOf(data.settings.defaultTaxRate.toString()) }
    var showBackupPreview by remember { mutableStateOf<String?>(null) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!perms.canModifySettings) {
            item {
                RbacLockedBanner(role, "System Settings & Backup", "Owner")
            }
        }

        item {
            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                Text("Company Branding & Tax Configuration", style = MaterialTheme.typography.titleMedium, color = Emerald400)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    enabled = perms.canModifySettings,
                    label = { Text("Company / Organization Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    enabled = perms.canModifySettings,
                    label = { Text("Invoice & Receipt Tagline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = taxRateStr,
                    onValueChange = { taxRateStr = it },
                    enabled = perms.canModifySettings,
                    label = { Text("Default FBR / GST Tax Rate (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Display Currency Switcher", style = MaterialTheme.typography.labelMedium, color = Cyan400)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CurrencyCode.entries) { code ->
                        FilterChip(
                            selected = selectedCurrency == code.name,
                            onClick = { if (perms.canModifySettings) selectedCurrency = code.name },
                            label = { Text(code.displayLabel) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveSettings(
                            companyName,
                            tagline,
                            selectedCurrency,
                            (taxRateStr.toDoubleOrNull() ?: 17.0).coerceIn(0.0, 50.0)
                        )
                    },
                    enabled = perms.canModifySettings,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_settings_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Enterprise Config", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                Text("JSON System Backup & Restore", style = MaterialTheme.typography.titleMedium, color = Cyan400)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Export branches, SKUs, CRM customers, suppliers, and settings as JSON, or restore settings from a backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val json = SystemBackupManager.exportWorkspaceJson(
                                settings = data.settings,
                                branches = data.branches,
                                products = data.products,
                                customers = data.customers,
                                suppliers = data.suppliers,
                                ledgerEntries = data.ledgerEntries
                            )
                            PrintDocumentHelper.copyToClipboard(context, "NexusCore Backup JSON", json)
                            showBackupPreview = json
                            onShowMessage("Full JSON backup copied to clipboard")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { showRestoreDialog = true },
                        enabled = perms.canModifySettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore JSON")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onReseedDemoData,
                    enabled = perms.canModifySettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Cyan400)
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh / Re-seed Realistic Demo Data")
                }
            }
        }

        item {
            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                Text("Cloud Session & Account", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Signed in as: $userEmail", style = MaterialTheme.typography.bodySmall, color = Emerald400)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Rose400, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out", color = Rose400)
                }
            }
        }
    }

    if (showBackupPreview != null) {
        AlertDialog(
            onDismissRequest = { showBackupPreview = null },
            title = { Text("JSON Backup Preview (Copied)") },
            text = {
                Text(showBackupPreview!!.take(900) + if (showBackupPreview!!.length > 900) "\n…" else "", style = MaterialTheme.typography.labelSmall)
            },
            confirmButton = { TextButton(onClick = { showBackupPreview = null }) { Text("Done") } }
        )
    }

    if (showRestoreDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Backup JSON") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste NexusCore JSON backup") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackupJson(jsonInput)
                        showRestoreDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
                ) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }
}
