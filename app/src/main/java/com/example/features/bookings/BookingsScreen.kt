package com.example.features.bookings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lib.math.InventoryScienceEngine
import com.example.lib.validators.ErpValidators
import com.example.types.Booking
import com.example.types.Customer
import com.example.types.StaffMember
import com.example.ui.components.EnterpriseCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Rose400
import com.example.viewmodel.ErpWorkspaceData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookingsScreen(
    data: ErpWorkspaceData,
    onAddBooking: (Booking) -> Unit,
    onUpdateStatus: (Booking, String) -> Unit
) {
    val activeBranch = data.settings.activeBranchId
    val currency = data.currencyCode
    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val scopedBookings = remember(data.bookings, activeBranch, statusFilter) {
        data.bookings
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
                modifier = Modifier.testTag("add_booking_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Booking")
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
                items(listOf("ALL", "SCHEDULED", "CONFIRMED", "COMPLETED", "CANCELLED")) { st ->
                    FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st) })
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(scopedBookings, key = { it.id }) { bk ->
                    val dateStr = SimpleDateFormat("EEE, dd MMM • HH:mm", Locale.US).format(Date(bk.startEpochMs))
                    val tone = when (bk.status) {
                        "CONFIRMED", "COMPLETED" -> StatusTone.EMERALD
                        "SCHEDULED" -> StatusTone.AMBER
                        else -> StatusTone.ROSE
                    }
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Cyan400)
                                Spacer(Modifier.width(8.dp))
                                Text(dateStr, style = MaterialTheme.typography.labelMedium, color = Cyan400)
                            }
                            StatusPill(bk.status, tone)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(bk.serviceName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${bk.customerName} • Resource: ${bk.resourceName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Staff: ${bk.staffName} • ${bk.durationMinutes} min • ${InventoryScienceEngine.formatMoney(bk.fee, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald400
                        )
                        if (bk.notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(bk.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        if (bk.status == "SCHEDULED" || bk.status == "CONFIRMED") {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (bk.status == "SCHEDULED") {
                                    Button(
                                        onClick = { onUpdateStatus(bk, "CONFIRMED") },
                                        colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) { Text("Confirm") }
                                }
                                if (bk.status == "CONFIRMED") {
                                    Button(
                                        onClick = { onUpdateStatus(bk, "COMPLETED") },
                                        colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) { Text("Complete") }
                                }
                                OutlinedButton(
                                    onClick = { onUpdateStatus(bk, "CANCELLED") },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp)
                                ) { Text("Cancel", color = Rose400) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && data.customers.isNotEmpty() && data.staff.isNotEmpty()) {
        CreateBookingDialog(
            data = data,
            onDismiss = { showCreateDialog = false },
            onConfirm = { booking ->
                showCreateDialog = false
                onAddBooking(booking)
            }
        )
    }
}

@Composable
private fun CreateBookingDialog(
    data: ErpWorkspaceData,
    onDismiss: () -> Unit,
    onConfirm: (Booking) -> Unit
) {
    val branchId = if (data.settings.activeBranchId == "ALL") (data.branches.firstOrNull()?.id ?: "br_hq") else data.settings.activeBranchId
    var selectedCustomer by remember { mutableStateOf(data.customers.first()) }
    var selectedStaff by remember { mutableStateOf(data.staff.first()) }
    var serviceName by remember { mutableStateOf("Enterprise POS Deployment") }
    var resourceName by remember { mutableStateOf("Implementation Lab A") }
    var hoursFromNowStr by remember { mutableStateOf("2") }
    var durationStr by remember { mutableStateOf("60") }
    var feeStr by remember { mutableStateOf("15000") }

    val startEpoch = System.currentTimeMillis() + ((hoursFromNowStr.toLongOrNull() ?: 2L).coerceAtLeast(1L) * 3_600_000L)
    val duration = (durationStr.toLongOrNull() ?: 60L).coerceIn(15L, 480L)
    val conflict = remember(selectedStaff, resourceName, hoursFromNowStr, durationStr, data.bookings) {
        ErpValidators.findBookingConflict(
            existingBookings = data.bookings,
            branchId = branchId,
            staffId = selectedStaff.id,
            resourceName = resourceName,
            startEpochMs = startEpoch,
            durationMinutes = duration
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Client Booking") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Client", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(data.customers) { c: Customer ->
                            FilterChip(selected = selectedCustomer.id == c.id, onClick = { selectedCustomer = c }, label = { Text(c.name.take(15)) })
                        }
                    }
                }
                item {
                    Text("Assign Staff", style = MaterialTheme.typography.labelSmall, color = Emerald400)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(data.staff) { s: StaffMember ->
                            FilterChip(selected = selectedStaff.id == s.id, onClick = { selectedStaff = s }, label = { Text(s.fullName.take(15)) })
                        }
                    }
                }
                item { OutlinedTextField(value = serviceName, onValueChange = { serviceName = it }, label = { Text("Service") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = resourceName, onValueChange = { resourceName = it }, label = { Text("Room / Resource") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hoursFromNowStr,
                            onValueChange = { hoursFromNowStr = it },
                            label = { Text("Hours from now") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationStr,
                            onValueChange = { durationStr = it },
                            label = { Text("Duration (min)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = feeStr,
                        onValueChange = { feeStr = it },
                        label = { Text("Service Fee (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (conflict != null) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Rose400)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Conflict detected with ${conflict.customerName} (${conflict.staffName} / ${conflict.resourceName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Rose400
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        Booking(
                            customerId = selectedCustomer.id,
                            customerName = selectedCustomer.name,
                            serviceName = serviceName.trim().ifBlank { "Consultation" },
                            resourceName = resourceName.trim().ifBlank { "Suite 1" },
                            staffId = selectedStaff.id,
                            staffName = selectedStaff.fullName,
                            branchId = branchId,
                            startEpochMs = startEpoch,
                            durationMinutes = duration,
                            fee = (feeStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            status = "SCHEDULED",
                            notes = "Scheduled via NexusCore Mobile"
                        )
                    )
                },
                enabled = conflict == null,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Color(0xFF022C22))
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
