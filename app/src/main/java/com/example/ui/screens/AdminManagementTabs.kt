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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllocationEngine
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryFilterBucket
import com.example.data.model.InquiryStatus
import com.example.data.model.TeamFilter
import com.example.ui.components.AnimatedPopupCard
import com.example.ui.components.DutyStatusBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InquiryStatusBadge
import com.example.ui.components.KudosDeleteConfirmDialog
import com.example.ui.components.SwipeToDeleteRow
import com.example.ui.components.formatTimestampRelative
import com.example.ui.theme.AlertRed
import com.example.ui.theme.DispatchAmber
import com.example.ui.theme.GeistMono
import com.example.ui.theme.KudosBlack
import com.example.ui.theme.KudosYellow
import com.example.ui.theme.SignalGreen
import com.example.ui.viewmodel.AdminDashboardSnapshot

@Composable
fun AdminInquiriesTab(
    snapshot: AdminDashboardSnapshot,
    selectedFilter: InquiryFilterBucket,
    onFilterSelected: (InquiryFilterBucket) -> Unit,
    onCreateInquiryClick: () -> Unit,
    onOpenInquiry: (Inquiry) -> Unit,
    onDeleteInquiry: (Inquiry) -> Unit = {}
) {
    var pendingDelete by remember { mutableStateOf<Inquiry?>(null) }
    val filtered = remember(snapshot.inquiries, selectedFilter) {
        snapshot.inquiries.filter { selectedFilter.matches(it.parsedStatus) }
    }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = KudosBlack,
        selectedLabelColor = KudosYellow
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InquiryFilterBucket.entries.forEach { bucket ->
                val count = snapshot.inquiries.count { bucket.matches(it.parsedStatus) }
                FilterChip(
                    selected = selectedFilter == bucket,
                    onClick = { onFilterSelected(bucket) },
                    shape = RoundedCornerShape(50),
                    colors = chipColors,
                    label = {
                        Text(
                            "${bucket.label} ($count)",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("inquiry_filter_${bucket.name.lowercase()}")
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
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    "Swipe left on any inquiry to delete",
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
                title = "No ${selectedFilter.label.lowercase()} inquiries",
                description = if (selectedFilter == InquiryFilterBucket.ALL) {
                    "Create a new student inquiry with UK postcode lookup to auto-assign the nearest live instructor."
                } else {
                    "Switch filter or create a new student inquiry."
                },
                action = {
                    Button(
                        onClick = onCreateInquiryClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KudosBlack,
                            contentColor = KudosYellow
                        ),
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 144.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, inq ->
                    val offeredName = if (inq.offeredEmployeeId.isNotBlank()) {
                        snapshot.employees.firstOrNull { it.id == inq.offeredEmployeeId }?.fullName
                    } else null
                    AnimatedPopupCard(delayMillis = (idx * 30).coerceAtMost(180)) {
                        SwipeToDeleteRow(
                            onRequestDelete = { pendingDelete = inq },
                            cornerRadiusDp = 20,
                            modifier = Modifier.testTag("inquiry_swipe_${inq.id}")
                        ) {
                            Surface(
                                onClick = { onOpenInquiry(inq) },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            inq.studentName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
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
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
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
    selectedFilter: TeamFilter,
    onFilterSelected: (TeamFilter) -> Unit,
    onAddEmployee: () -> Unit,
    onEditEmployee: (Employee) -> Unit,
    onToggleActive: (Employee) -> Unit,
    onDeleteEmployee: (Employee) -> Unit = {},
    onTestAsEmployee: (Employee) -> Unit
) {
    val locByEmp = remember(snapshot.locations) { snapshot.locations.associateBy { it.employeeId } }
    val now = System.currentTimeMillis()
    var pendingDelete by remember { mutableStateOf<Employee?>(null) }

    val filteredEmployees = remember(snapshot.employees, selectedFilter) {
        when (selectedFilter) {
            TeamFilter.ALL -> snapshot.employees
            TeamFilter.ONLINE -> snapshot.employees.filter { it.active && it.parsedDutyStatus == DutyStatus.ONLINE }
            TeamFilter.OFFLINE -> snapshot.employees.filter { !it.active || it.parsedDutyStatus != DutyStatus.ONLINE }
        }
    }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = KudosBlack,
        selectedLabelColor = KudosYellow
    )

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
                    "Swipe left on any instructor to delete",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onAddEmployee,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KudosBlack,
                    contentColor = KudosYellow
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_employee_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add", maxLines = 1, softWrap = false)
            }
        }

        // Synced Online / Offline / All Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TeamFilter.entries.forEach { filter ->
                val count = when (filter) {
                    TeamFilter.ALL -> snapshot.totalEmployees
                    TeamFilter.ONLINE -> snapshot.onlineEmployees
                    TeamFilter.OFFLINE -> snapshot.offlineEmployees
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    shape = RoundedCornerShape(50),
                    colors = chipColors,
                    label = { Text("${filter.label} ($count)", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("team_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (filteredEmployees.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Groups,
                title = if (selectedFilter == TeamFilter.ALL) "No instructors added yet" else "No ${selectedFilter.label.lowercase()} instructors",
                description = if (selectedFilter == TeamFilter.ALL) {
                    "Add driving instructors using their Google email addresses, or load the starter demo fleet from Overview."
                } else {
                    "Try switching the filter above to see the rest of your team."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filteredEmployees, key = { _, it -> it.id }) { idx, emp ->
                    val loc = locByEmp[emp.id]
                    val fresh = AllocationEngine.isLocationFresh(
                        loc,
                        now,
                        snapshot.settings.locationFreshnessMinutes
                    )
                    AnimatedPopupCard(delayMillis = (idx * 30).coerceAtMost(180)) {
                        SwipeToDeleteRow(
                            onRequestDelete = { pendingDelete = emp },
                            cornerRadiusDp = 20,
                            modifier = Modifier.testTag("employee_swipe_${emp.id}")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(KudosBlack)
                                                .border(1.2.dp, KudosYellow.copy(alpha = 0.65f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = emp.fullName.split(" ").take(2)
                                                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                                    .joinToString(""),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = KudosYellow,
                                                maxLines = 1
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                emp.fullName + if (!emp.active) " (Paused)" else "",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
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
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                emp.phone,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = GeistMono),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "GPS: ${formatTimestampRelative(loc?.updatedAt)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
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
                                            shape = RoundedCornerShape(12.dp)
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
