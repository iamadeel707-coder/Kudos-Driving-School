package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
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
import com.example.data.model.InquiryFilterBucket
import com.example.data.model.ServiceArea
import com.example.data.model.TeamFilter
import com.example.data.remote.DispatchDeliveryReport
import com.example.data.remote.GmailAuthUiState
import com.example.data.remote.InstructorMessagingService
import com.example.ui.components.AnimatedPopupCard
import com.example.ui.components.DispatchOsmMap
import com.example.ui.components.DutyStatusBadge
import com.example.ui.components.InquiryStatusBadge
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.KudosSectionHeader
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
import com.example.ui.theme.GeistMono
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
    onJumpToMap: () -> Unit,
    onOpenTeamFilter: (TeamFilter) -> Unit,
    onOpenInquiryFilter: (InquiryFilterBucket) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Apple-inspired obsidian hero card with subtle yellow accent
        item {
            AnimatedPopupCard(delayMillis = 0) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = KudosBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, KudosYellow.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF171717), Color(0xFF20201C))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (snapshot.freshOnlineEmployees > 0) SignalGreen else KudosYellow)
                                        )
                                        Text(
                                            text = "${snapshot.freshOnlineEmployees} live now",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
                                            color = KudosYellow,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Kudos Leads Centre",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Tap any card below to jump straight into its filtered list.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.68f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Image(
                                    painter = painterResource(R.drawable.kudos_logo),
                                    contentDescription = "Kudos Driving School emblem",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.5.dp, KudosYellow.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onCreateInquiryClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("create_new_inquiry_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KudosYellow,
                                        contentColor = KudosBlack
                                    )
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "New Inquiry",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = onJumpToMap,
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                                ) {
                                    Icon(
                                        Icons.Filled.Map,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Map", color = Color.White, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }

        // First-time Demo Seeder helper
        if (snapshot.employees.isEmpty() && snapshot.inquiries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DispatchBlueContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DispatchBlue.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Load Starter Test Fleet",
                            style = MaterialTheme.typography.titleMedium,
                            color = DispatchBlue
                        )
                        Text(
                            "Populates 10 demo instructors across Birmingham & SW London plus 5 sample inquiries to explore maps and leads immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DispatchBlue.copy(alpha = 0.9f)
                        )
                        Button(
                            onClick = onSeedDemoClick,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("seed_demo_data_button")
                        ) {
                            Icon(Icons.Filled.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Load Demo Fleet", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Unallocated Alert Banner (clickable -> opens Unallocated inquiries!)
        if (snapshot.unallocatedInquiries > 0) {
            item {
                Surface(
                    onClick = { onOpenInquiryFilter(InquiryFilterBucket.UNALLOCATED) },
                    shape = RoundedCornerShape(18.dp),
                    color = AlertRedContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AlertRed.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertRed)
                        Text(
                            text = "${snapshot.unallocatedInquiries} unallocated inquiry needs attention · Tap to view",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertRed,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Interactive Fleet Status Section (every card navigates to Team tab filtered!)
        item {
            AnimatedPopupCard(delayMillis = 60) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KudosSectionHeader(
                        title = "Fleet Status",
                        subtitle = "Tap a card to inspect instructors"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            label = "Instructors",
                            value = snapshot.totalEmployees.toString(),
                            icon = Icons.Filled.Groups,
                            accentColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onOpenTeamFilter(TeamFilter.ALL) },
                            modifier = Modifier.weight(1f).testTag("kpi_fleet_all")
                        )
                        KpiMetricCard(
                            label = "Online",
                            value = snapshot.onlineEmployees.toString(),
                            subtitle = "${snapshot.freshOnlineEmployees} live",
                            icon = Icons.Filled.RadioButtonChecked,
                            accentColor = SignalGreen,
                            containerColor = SignalGreenContainer,
                            onClick = { onOpenTeamFilter(TeamFilter.ONLINE) },
                            modifier = Modifier.weight(1f).testTag("kpi_fleet_online")
                        )
                        KpiMetricCard(
                            label = "Offline",
                            value = snapshot.offlineEmployees.toString(),
                            icon = Icons.Filled.RadioButtonUnchecked,
                            accentColor = OfflineSlate,
                            containerColor = OfflineSlateContainer,
                            onClick = { onOpenTeamFilter(TeamFilter.OFFLINE) },
                            modifier = Modifier.weight(1f).testTag("kpi_fleet_offline")
                        )
                    }
                }
            }
        }

        // Interactive Inquiry Pipeline Section (every card navigates to Inquiries tab filtered!)
        item {
            AnimatedPopupCard(delayMillis = 120) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KudosSectionHeader(
                        title = "Inquiry Pipeline",
                        subtitle = "Tap any stage to open those entries"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiMetricCard(
                                label = "Pending",
                                value = snapshot.availableInquiries.toString(),
                                icon = Icons.Filled.MarkEmailRead,
                                accentColor = DispatchBlue,
                                containerColor = DispatchBlueContainer,
                                onClick = { onOpenInquiryFilter(InquiryFilterBucket.PENDING) },
                                modifier = Modifier.weight(1f).testTag("kpi_pipeline_pending")
                            )
                            KpiMetricCard(
                                label = "Assigned",
                                value = snapshot.assignedInquiries.toString(),
                                icon = Icons.Filled.AssignmentInd,
                                accentColor = SignalGreen,
                                containerColor = SignalGreenContainer,
                                onClick = { onOpenInquiryFilter(InquiryFilterBucket.ASSIGNED) },
                                modifier = Modifier.weight(1f).testTag("kpi_pipeline_assigned")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiMetricCard(
                                label = "Completed",
                                value = snapshot.completedInquiries.toString(),
                                icon = Icons.Filled.CheckCircle,
                                accentColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                onClick = { onOpenInquiryFilter(InquiryFilterBucket.COMPLETED) },
                                modifier = Modifier.weight(1f).testTag("kpi_pipeline_completed")
                            )
                            KpiMetricCard(
                                label = "Rejected",
                                value = snapshot.rejectedInquiries.toString(),
                                icon = Icons.Filled.Cancel,
                                accentColor = AlertRed,
                                containerColor = AlertRedContainer,
                                onClick = { onOpenInquiryFilter(InquiryFilterBucket.REJECTED) },
                                modifier = Modifier.weight(1f).testTag("kpi_pipeline_rejected")
                            )
                        }
                    }
                }
            }
        }

        // Recent Allocation Activity
        item {
            KudosSectionHeader(
                title = "Recent Activity",
                subtitle = "Latest automated & manual allocations"
            )
        }
        if (snapshot.history.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Text(
                        text = "No activity yet. Create an inquiry or load the demo fleet to see live allocation events.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(snapshot.history.take(8), key = { it.id }) { event ->
                val linkedInquiry = snapshot.inquiries.firstOrNull { it.id == event.inquiryId }
                Surface(
                    onClick = { if (linkedInquiry != null) onOpenInquiry(linkedInquiry) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                "${event.parsedAction.displayName} · ${event.studentName}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                event.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                event.postcode,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                formatTimeShort(event.createdAt),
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
        // Area filters (clean Apple-style pills)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = KudosBlack,
                selectedLabelColor = KudosYellow
            )
            FilterChip(
                selected = selectedArea == null,
                onClick = { onAreaSelected(null) },
                shape = RoundedCornerShape(50),
                colors = chipColors,
                label = { Text("All Areas", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("map_filter_all")
            )
            FilterChip(
                selected = selectedArea == ServiceArea.BIRMINGHAM,
                onClick = { onAreaSelected(ServiceArea.BIRMINGHAM) },
                shape = RoundedCornerShape(50),
                colors = chipColors,
                label = { Text("Birmingham", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("map_filter_birmingham")
            )
            FilterChip(
                selected = selectedArea == ServiceArea.SOUTH_WEST_LONDON,
                onClick = { onAreaSelected(ServiceArea.SOUTH_WEST_LONDON) },
                shape = RoundedCornerShape(50),
                colors = chipColors,
                label = { Text("SW London", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("map_filter_sw_london")
            )
        }

        // Color Legend
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp),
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
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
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
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                when (sel) {
                    is MapSelection.EmployeePin -> {
                        val emp = sel.employee
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(emp.fullName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${emp.parsedArea.displayName} · ${emp.parsedTransmission.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "GPS: ${formatTimestampRelative(sel.location?.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
                                    color = if (sel.fresh) SignalGreen else DispatchAmber
                                )
                            }
                            DutyStatusBadge(emp.parsedDutyStatus, stale = emp.parsedDutyStatus == DutyStatus.ONLINE && !sel.fresh)
                        }
                    }
                    is MapSelection.InquiryPin -> {
                        val inq = sel.inquiry
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(inq.studentName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${inq.postcode} · ${inq.address}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (inq.assignedEmployeeName.isNotBlank()) {
                                    Text(
                                        "Assigned: ${inq.assignedEmployeeName} (${AllocationEngine.formatDistance(inq.distanceKm)})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
                                        color = SignalGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                InquiryStatusBadge(inq.parsedStatus, inq.urgent)
                                OutlinedButton(
                                    onClick = { onOpenInquiry(inq) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Manage", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(78.dp))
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

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = KudosYellow,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        KudosSectionHeader(
            title = "Rules & Messaging",
            subtitle = "Auto-allocation thresholds and live channels"
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Allocation Thresholds", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = timeoutStr,
                    onValueChange = { timeoutStr = it.filter(Char::isDigit).take(2) },
                    label = { Text("Offer timeout (minutes)") },
                    supportingText = { Text("Expired offers auto-cascade to next nearest") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = freshnessStr,
                    onValueChange = { freshnessStr = it.filter(Char::isDigit).take(2) },
                    label = { Text("Max GPS age (minutes)") },
                    supportingText = { Text("Older locations are excluded from auto-assign") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = radiusStr,
                    onValueChange = { radiusStr = it.filter(Char::isDigit).take(3) },
                    label = { Text("Max search radius (km)") },
                    supportingText = { Text("Instructors farther than this are skipped") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Automatic reassignment", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Offer to next nearest on reject or timeout",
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
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KudosBlack,
                        contentColor = KudosYellow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_settings_button")
                ) {
                    Text("Save Leads Settings", maxLines = 1, softWrap = false)
                }
            }
        }

        // Live Messaging Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gmail Auto-Send", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (adminEmail.isNotBlank()) "From: $adminEmail" else "Google account email",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Enable Gmail API in Google Cloud", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onConnectGmail,
                        enabled = !gmailAuthState.isChecking && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gmailAuthState.isConnected) MaterialTheme.colorScheme.surfaceVariant else KudosYellow,
                            contentColor = if (gmailAuthState.isConnected) MaterialTheme.colorScheme.onSurface else KudosBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("connect_gmail_button")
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("test_gmail_button")
                    ) {
                        Text("Send Test", maxLines = 1, softWrap = false)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SignalGreenContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Forum, contentDescription = null, tint = SignalGreen, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WhatsApp Business API", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (isWhatsAppApiConfigured) {
                                    "Meta Cloud API active — auto-sending live."
                                } else {
                                    "One-tap WhatsApp fallback active. Add Meta secrets for silent auto-send."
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
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Last lead (${latestDelivery.employeeName} · ${latestDelivery.inquiryPostcode}): ${latestDelivery.shortSummary()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Honest Free-Tier Architecture Note
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Zero-Cost Stack", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "• Maps: Free OpenStreetMap tiles (osmdroid)\n" +
                            "• Postcodes: Free UK postcodes.io REST API\n" +
                            "• Email: Official Gmail API\n" +
                            "• WhatsApp: Cloud API + instant wa.me fallback\n" +
                            "• Team Chat: Live Firestore real-time channel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
