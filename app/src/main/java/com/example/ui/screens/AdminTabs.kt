package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AllocationEngine
import com.example.data.model.DispatchSettings
import com.example.data.model.DutyStatus
import com.example.data.model.Inquiry
import com.example.data.model.ServiceArea
import com.example.data.remote.DispatchDeliveryReport
import com.example.data.remote.GmailAuthUiState
import com.example.data.remote.InstructorMessagingService
import com.example.ui.components.AnimatedPopupCard
import com.example.ui.components.DispatchOsmMap
import com.example.ui.components.DutyStatusBadge
import com.example.ui.components.InquiryStatusBadge
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LegendDot
import com.example.ui.components.MapSelection
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeShort
import com.example.ui.components.formatTimestampRelative
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.DispatchAmber
import com.example.ui.theme.DispatchAmberContainer
import com.example.ui.theme.DispatchBlue
import com.example.ui.theme.DispatchBlueContainer
import com.example.ui.theme.KudosBlack
import com.example.ui.theme.KudosYellow
import com.example.ui.theme.OfflineSlate
import com.example.ui.theme.OfflineSlateContainer
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer
import com.example.ui.viewmodel.AdminDashboardSnapshot

@Composable
fun AdminOverviewTab(
    snapshot: AdminDashboardSnapshot,
    isBusy: Boolean,
    onCreateInquiryClick: () -> Unit,
    onSeedDemoClick: () -> Unit,
    onOpenInquiry: (Inquiry) -> Unit,
    onJumpToMap: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Primary Action Banner (Kudos Black & Signal Yellow)
        item {
            AnimatedPopupCard(delayMillis = 0) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = KudosBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, KudosYellow.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kudos Leads Centre",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${snapshot.freshOnlineEmployees} live GPS instructors ready for leads",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Image(
                                painter = painterResource(R.drawable.kudos_logo),
                                contentDescription = "Kudos Driving School emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, KudosYellow.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onCreateInquiryClick,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("create_new_inquiry_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KudosYellow,
                                    contentColor = KudosBlack
                                )
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Inquiry", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onJumpToMap,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    KudosYellow.copy(alpha = 0.65f)
                                )
                            ) {
                                Text("Map", color = Color.White, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // First-time Demo Seeder helper (strictly dummy test accounts & student data)
        if (snapshot.employees.isEmpty() && snapshot.inquiries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DispatchBlueContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Load Starter Test Fleet (Dummy Data)",
                            style = MaterialTheme.typography.titleMedium,
                            color = DispatchBlue
                        )
                        Text(
                            "Populates 10 demo instructors (5 Birmingham, 5 South West London) and 5 sample student inquiries so you can test live maps, nearest allocation, and reassignment immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DispatchBlue
                        )
                        Button(
                            onClick = onSeedDemoClick,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("seed_demo_data_button")
                        ) {
                            Icon(Icons.Filled.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Load Demo Fleet", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Unallocated Alert Banner
        if (snapshot.unallocatedInquiries > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AlertRedContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertRed)
                        Text(
                            text = "${snapshot.unallocatedInquiries} unallocated inquiry requires manual assignment or online instructors.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertRed,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Employee KPIs
        item {
            AnimatedPopupCard(delayMillis = 70) {
                Column {
                    Text("Fleet Status", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard(
                            label = "Instructors",
                            value = snapshot.totalEmployees.toString(),
                            icon = Icons.Filled.Groups,
                            accentColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            label = "Online",
                            value = snapshot.onlineEmployees.toString(),
                            subtitle = "${snapshot.freshOnlineEmployees} live",
                            icon = Icons.Filled.RadioButtonChecked,
                            accentColor = SignalGreen,
                            containerColor = SignalGreenContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            label = "Offline",
                            value = snapshot.offlineEmployees.toString(),
                            icon = Icons.Filled.RadioButtonUnchecked,
                            accentColor = OfflineSlate,
                            containerColor = OfflineSlateContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Inquiry KPIs
        item {
            AnimatedPopupCard(delayMillis = 140) {
                Column {
                    Text("Inquiry Pipeline", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiMetricCard(
                                label = "Pending",
                                value = snapshot.availableInquiries.toString(),
                                icon = Icons.Filled.MarkEmailRead,
                                accentColor = DispatchBlue,
                                containerColor = DispatchBlueContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                label = "Assigned",
                                value = snapshot.assignedInquiries.toString(),
                                icon = Icons.Filled.AssignmentInd,
                                accentColor = SignalGreen,
                                containerColor = SignalGreenContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiMetricCard(
                                label = "Completed",
                                value = snapshot.completedInquiries.toString(),
                                icon = Icons.Filled.CheckCircle,
                                accentColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                label = "Rejected",
                                value = snapshot.rejectedInquiries.toString(),
                                icon = Icons.Filled.Cancel,
                                accentColor = AlertRed,
                                containerColor = AlertRedContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Recent Allocation Events
        item {
            Text("Recent Allocation Activity", style = MaterialTheme.typography.titleMedium)
        }
        items(snapshot.history.take(8), key = { it.id }) { event ->
            val linkedInquiry = snapshot.inquiries.firstOrNull { it.id == event.inquiryId }
            Surface(
                onClick = { if (linkedInquiry != null) onOpenInquiry(linkedInquiry) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${event.parsedAction.displayName} · ${event.studentName}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            event.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(event.postcode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(formatTimeShort(event.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminLiveMapTab(
    snapshot: AdminDashboardSnapshot,
    selectedArea: ServiceArea?,
    onAreaSelected: (ServiceArea?) -> Unit,
    onOpenInquiry: (Inquiry) -> Unit
) {
    var selection by remember { mutableStateOf<MapSelection?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Area filters (horizontally scrollable for narrow phones)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedArea == null,
                onClick = { onAreaSelected(null) },
                label = { Text("All Areas", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("map_filter_all")
            )
            FilterChip(
                selected = selectedArea == ServiceArea.BIRMINGHAM,
                onClick = { onAreaSelected(ServiceArea.BIRMINGHAM) },
                label = { Text("Birmingham", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("map_filter_birmingham")
            )
            FilterChip(
                selected = selectedArea == ServiceArea.SOUTH_WEST_LONDON,
                onClick = { onAreaSelected(ServiceArea.SOUTH_WEST_LONDON) },
                label = { Text("SW London", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("map_filter_sw_london")
            )
        }

        // Color Legend (wraps cleanly on narrow phones)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LegendDot(SignalGreen, "Live")
            LegendDot(OfflineSlate, "Offline")
            LegendDot(DispatchBlue, "New")
            LegendDot(DispatchAmber, "Assigned")
            LegendDot(AlertRed, "Urgent")
        }

        // OpenStreetMap Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
        ) {
            DispatchOsmMap(
                selectedArea = selectedArea,
                employees = snapshot.employees,
                locations = snapshot.locations,
                inquiries = snapshot.inquiries,
                freshnessMinutes = snapshot.settings.locationFreshnessMinutes,
                onMarkerSelected = { selection = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Marker Detail Card
        selection?.let { sel ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                when (sel) {
                    is MapSelection.EmployeePin -> {
                        val emp = sel.employee
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(emp.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${emp.parsedArea.displayName} · ${emp.parsedTransmission.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Last GPS: ${formatTimestampRelative(sel.location?.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel.fresh) SignalGreen else DispatchAmber
                                )
                            }
                            DutyStatusBadge(emp.parsedDutyStatus, stale = emp.parsedDutyStatus == DutyStatus.ONLINE && !sel.fresh)
                        }
                    }
                    is MapSelection.InquiryPin -> {
                        val inq = sel.inquiry
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inq.studentName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${inq.postcode} · ${inq.address}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (inq.assignedEmployeeName.isNotBlank()) {
                                    Text(
                                        "Assigned: ${inq.assignedEmployeeName} (${AllocationEngine.formatDistance(inq.distanceKm)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalGreen
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                InquiryStatusBadge(inq.parsedStatus, inq.urgent)
                                OutlinedButton(
                                    onClick = { onOpenInquiry(inq) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Manage")
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun AdminSettingsTab(
    settings: DispatchSettings,
    gmailAuthState: GmailAuthUiState,
    isWhatsAppApiConfigured: Boolean,
    adminEmail: String,
    latestDelivery: DispatchDeliveryReport?,
    isBusy: Boolean,
    onConnectGmail: () -> Unit,
    onSendTestEmail: () -> Unit,
    onSave: (offerTimeout: Long, freshness: Long, autoReassign: Boolean, maxRadiusKm: Double) -> Unit
) {
    val context = LocalContext.current
    var timeoutStr by remember(settings.offerTimeoutMinutes) { mutableStateOf(settings.offerTimeoutMinutes.toString()) }
    var freshnessStr by remember(settings.locationFreshnessMinutes) { mutableStateOf(settings.locationFreshnessMinutes.toString()) }
    var radiusStr by remember(settings.maxAllocationRadiusKm) { mutableStateOf(settings.maxAllocationRadiusKm.toInt().toString()) }
    var autoReassign by remember(settings.autoReassignEnabled) { mutableStateOf(settings.autoReassignEnabled) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Allocation Rules & Thresholds", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Configure how Kudos Driving School selects the nearest eligible instructor and handles outdated GPS or unanswered offers.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = timeoutStr,
                    onValueChange = { timeoutStr = it.filter(Char::isDigit).take(2) },
                    label = { Text("Offer response time limit (minutes)") },
                    supportingText = { Text("Expired offers auto-cascade to next nearest instructor") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = freshnessStr,
                    onValueChange = { freshnessStr = it.filter(Char::isDigit).take(2) },
                    label = { Text("Maximum live GPS age (minutes)") },
                    supportingText = { Text("Older locations are marked stale & excluded from allocation") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = radiusStr,
                    onValueChange = { radiusStr = it.filter(Char::isDigit).take(3) },
                    label = { Text("Max allocation search radius (km)") },
                    supportingText = { Text("Instructors farther than this are skipped") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic reassignment", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Offer to next nearest instructor on reject or timeout",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoReassign, onCheckedChange = { autoReassign = it })
                }

                Button(
                    onClick = {
                        onSave(
                            timeoutStr.toLongOrNull() ?: 5L,
                            freshnessStr.toLongOrNull() ?: 10L,
                            autoReassign,
                            radiusStr.toDoubleOrNull() ?: 35.0
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button")
                ) {
                    Text("Save Leads Settings")
                }
            }
        }

        // Live WhatsApp & Gmail Channels Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Live Instructor Messaging", style = MaterialTheme.typography.titleMedium)

                // Gmail Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Gmail Auto-Send", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (adminEmail.isNotBlank()) "From: $adminEmail" else "Sends from your Google account",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                gmailAuthState.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (gmailAuthState.isConnected) SignalGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = if (gmailAuthState.isConnected) "Connected" else "Setup",
                        containerColor = if (gmailAuthState.isConnected) SignalGreenContainer else DispatchAmberContainer,
                        contentColor = if (gmailAuthState.isConnected) SignalGreen else DispatchAmber,
                        dotColor = if (gmailAuthState.isConnected) SignalGreen else DispatchAmber
                    )
                }
                if (gmailAuthState.statusText.contains("disabled", ignoreCase = true)) {
                    OutlinedButton(
                        onClick = { InstructorMessagingService.openEnableGmailApiConsole(context) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Enable Gmail API in Google Cloud", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConnectGmail,
                        enabled = !gmailAuthState.isChecking && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gmailAuthState.isConnected) MaterialTheme.colorScheme.surfaceVariant else KudosYellow,
                            contentColor = if (gmailAuthState.isConnected) MaterialTheme.colorScheme.onSurface else KudosBlack
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("connect_gmail_button")
                    ) {
                        Text(
                            if (gmailAuthState.isConnected) "Reconnect" else "Connect Gmail",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onSendTestEmail,
                        enabled = !isBusy,
                        modifier = Modifier.height(48.dp).testTag("test_gmail_button")
                    ) {
                        Text("Send Test", maxLines = 1, softWrap = false)
                    }
                }

                // WhatsApp Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Forum, contentDescription = null, tint = SignalGreen)
                        Column {
                            Text("WhatsApp Business API", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (isWhatsAppApiConfigured) {
                                    "Meta Cloud API keys detected — auto-sending live."
                                } else {
                                    "Set WHATSAPP_PHONE_NUMBER_ID & WHATSAPP_ACCESS_TOKEN in AI Studio Secrets for silent auto-send. One-tap WhatsApp fallback works anytime."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = if (isWhatsAppApiConfigured) "Live API" else "Fallback",
                        containerColor = if (isWhatsAppApiConfigured) SignalGreenContainer else DispatchAmberContainer,
                        contentColor = if (isWhatsAppApiConfigured) SignalGreen else DispatchAmber,
                        dotColor = if (isWhatsAppApiConfigured) SignalGreen else DispatchAmber
                    )
                }

                if (latestDelivery != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Last lead (${latestDelivery.employeeName} · ${latestDelivery.inquiryPostcode}): ${latestDelivery.shortSummary()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Honest Free-Tier & Optional FCM Note
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Zero-Cost Architecture Notes", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "• Maps: Free OpenStreetMap tiles (osmdroid), no Google Maps billing key required.\n" +
                            "• Postcodes: Free UK postcodes.io REST API.\n" +
                            "• Email: Official Gmail API (free with your Google account).\n" +
                            "• WhatsApp: Meta WhatsApp Cloud API (1,000 free service conversations/month) plus instant wa.me one-tap fallback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
