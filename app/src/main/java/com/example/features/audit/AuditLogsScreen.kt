package com.example.features.audit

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.lib.math.InventoryScienceEngine
import com.example.ui.components.EnterpriseCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.Amber400
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.viewmodel.ErpWorkspaceData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuditLogsScreen(
    data: ErpWorkspaceData
) {
    val currency = data.currencyCode
    val activeBranch = data.settings.activeBranchId
    var roleFilter by remember { mutableStateOf("ALL") }

    val filteredLogs = remember(data.auditLogs, activeBranch, roleFilter) {
        data.auditLogs
            .filter { activeBranch == "ALL" || it.branchId == activeBranch || it.branchId == "ALL" }
            .filter { roleFilter == "ALL" || it.actorRole == roleFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Emerald400, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Append-Only Security Trail", style = MaterialTheme.typography.titleSmall, color = Emerald400)
            }
            StatusPill("${filteredLogs.size} events", StatusTone.CYAN)
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("ALL", "OWNER", "BRANCH_MANAGER", "ACCOUNTANT", "CASHIER")) { role ->
                FilterChip(selected = roleFilter == role, onClick = { roleFilter = role }, label = { Text(role) })
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredLogs, key = { it.id }) { log ->
                val tsStr = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US).format(log.createdAt?.toDate() ?: Date())
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(log.action, StatusTone.EMERALD)
                            StatusPill(log.actorRole, StatusTone.CYAN)
                        }
                        Text(tsStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${log.entityType} • ${log.actorEmail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (log.deltaAmount != 0.0) {
                            Text(
                                InventoryScienceEngine.formatMoney(log.deltaAmount, currency),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = if (log.deltaAmount > 0) Emerald400 else Rose400
                            )
                        }
                    }
                }
            }
        }
    }
}
