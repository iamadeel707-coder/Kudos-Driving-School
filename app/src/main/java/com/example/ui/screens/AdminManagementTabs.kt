package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllocationEngine
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryStatus
import com.example.ui.components.AnimatedPopupCard
import com.example.ui.components.DutyStatusBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InquiryStatusBadge
import com.example.ui.components.KudosDeleteConfirmDialog
import com.example.ui.components.SwipeToDeleteRow
import com.example.ui.components.formatTimestampRelative
import com.example.ui.theme.AlertRed
import com.example.ui.theme.DispatchAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.viewmodel.AdminDashboardSnapshot

@Composable
fun AdminInquiriesTab(
    snapshot: AdminDashboardSnapshot,
    onCreateInquiryClick: () -> Unit,
    onOpenInquiry: (Inquiry) -> Unit,
    onDeleteInquiry: (Inquiry) -> Unit = {}
) {
    var statusFilter by remember { mutableStateOf<InquiryStatus?>(null) }
    var pendingDelete by remember { mutableStateOf<Inquiry?>(null) }
    val filtered = remember(snapshot.inquiries, statusFilter) {
        if (statusFilter == null) snapshot.inquiries
        else snapshot.inquiries.filter { it.parsedStatus == statusFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = statusFilter == null,
                onClick = { statusFilter = null },
                label = { Text("All (${snapshot.inquiries.size})", maxLines = 1, softWrap = false) }
            )
            InquiryStatus.entries.forEach { st ->
                val count = snapshot.inquiries.count { it.parsedStatus == st }
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text("${st.displayName} ($count)", maxLines = 1, softWrap = false) }
                )
            }
        }

        if (filtered.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Filled.SwipeLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    "Swipe left on any inquiry to delete it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Inbox,
                title = "No inquiries in this view",
                description = "Create a new student inquiry with UK postcode lookup to auto-assign the nearest live instructor.",
                action = {
                    Button(
                        onClick = onCreateInquiryClick,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("New Inquiry", maxLines = 1, softWrap = false)
                    }
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, inq ->
                    val offeredName = if (inq.offeredEmployeeId.isNotBlank()) {
                        snapshot.employees.firstOrNull { it.id == inq.offeredEmployeeId }?.fullName
                    } else null
                    AnimatedPopupCard(delayMillis = (idx * 35).coerceAtMost(210)) {
                        SwipeToDeleteRow(
                            onRequestDelete = { pendingDelete = inq },
                            modifier = Modifier.testTag("inquiry_swipe_${inq.id}")
                        ) {
                            Surface(
                                onClick = { onOpenInquiry(inq) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            inq.studentName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        InquiryStatusBadge(inq.parsedStatus, inq.urgent)
                                    }
                                    Text(
                                        "${inq.postcode} · ${inq.parsedArea.displayName} · ${inq.address}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            when {
                                                inq.assignedEmployeeName.isNotBlank() ->
                                                    "Assigned: ${inq.assignedEmployeeName}"
                                                offeredName != null ->
                                                    "Offered to: $offeredName"
                                                inq.parsedStatus == InquiryStatus.UNALLOCATED ->
                                                    "Needs instructor assignment"
                                                else -> "Tap to allocate or inspect"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = when {
                                                inq.assignedEmployeeName.isNotBlank() -> SignalGreen
                                                offeredName != null -> DispatchAmber
                                                inq.parsedStatus == InquiryStatus.UNALLOCATED -> AlertRed
                                                else -> MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (inq.distanceKm > 0.0) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                AllocationEngine.formatDistance(inq.distanceKm),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    pendingDelete?.let { target ->
        KudosDeleteConfirmDialog(
            title = "Delete Inquiry?",
            message = "Permanently remove ${target.studentName} (${target.postcode}) from Kudos Driving School?",
            onConfirm = {
                onDeleteInquiry(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
fun AdminEmployeesTab(
    snapshot: AdminDashboardSnapshot,
    onAddEmployee: () -> Unit,
    onEditEmployee: (Employee) -> Unit,
    onToggleActive: (Employee) -> Unit,
    onDeleteEmployee: (Employee) -> Unit = {},
    onTestAsEmployee: (Employee) -> Unit
) {
    val locByEmp = remember(snapshot.locations) { snapshot.locations.associateBy { it.employeeId } }
    val now = System.currentTimeMillis()
    var pendingDelete by remember { mutableStateOf<Employee?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    "Instructors (${snapshot.employees.size})",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Birmingham & SW London fleet · Swipe left to delete",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onAddEmployee,
                modifier = Modifier.height(48.dp).testTag("add_employee_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add", maxLines = 1, softWrap = false)
            }
        }

        if (snapshot.employees.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Groups,
                title = "No instructors added yet",
                description = "Add driving instructors using their Google email addresses, or load the starter demo fleet from Overview."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(snapshot.employees, key = { _, it -> it.id }) { idx, emp ->
                    val loc = locByEmp[emp.id]
                    val fresh = AllocationEngine.isLocationFresh(
                        loc,
                        now,
                        snapshot.settings.locationFreshnessMinutes
                    )
                    AnimatedPopupCard(delayMillis = (idx * 35).coerceAtMost(210)) {
                        SwipeToDeleteRow(
                            onRequestDelete = { pendingDelete = emp },
                            modifier = Modifier.testTag("employee_swipe_${emp.id}")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = emp.fullName.split(" ").take(2)
                                                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                                    .joinToString(""),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                emp.fullName + if (!emp.active) " (Paused)" else "",
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${emp.parsedArea.displayName} · ${emp.parsedTransmission.displayName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        DutyStatusBadge(
                                            emp.parsedDutyStatus,
                                            stale = emp.parsedDutyStatus == DutyStatus.ONLINE && !fresh
                                        )
                                    }

                                    Text(
                                        "${emp.email} · ${emp.vehicleReg.ifBlank { "No reg" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                emp.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "GPS: ${formatTimestampRelative(loc?.updatedAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (fresh && emp.parsedDutyStatus == DutyStatus.ONLINE) SignalGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { onTestAsEmployee(emp) },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Filled.PersonPin, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Preview", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { onEditEmployee(emp) }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit instructor")
                                        }
                                        IconButton(onClick = { onToggleActive(emp) }) {
                                            Icon(
                                                imageVector = if (emp.active) Icons.Filled.Block else Icons.Filled.CheckCircle,
                                                contentDescription = if (emp.active) "Pause instructor" else "Enable instructor",
                                                tint = if (emp.active) DispatchAmber else SignalGreen
                                            )
                                        }
                                        IconButton(onClick = { pendingDelete = emp }) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete instructor",
                                                tint = AlertRed
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    pendingDelete?.let { emp ->
        KudosDeleteConfirmDialog(
            title = "Delete Instructor?",
            message = "Permanently remove ${emp.fullName} (${emp.email}) and their live GPS record?",
            onConfirm = {
                onDeleteEmployee(emp)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}
