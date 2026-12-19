package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AllocationEngine
import com.example.data.model.DispatchNotification
import com.example.data.model.DispatchSettings
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryStatus
import com.example.data.model.LiveLocation
import com.example.data.model.UiState
import com.example.service.LocationTrackingService
import com.example.service.TrackingTelemetry
import com.example.ui.components.DispatchOsmMap
import com.example.ui.components.DutyStatusBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FullScreenLoading
import com.example.ui.components.InquiryStatusBadge
import com.example.ui.components.formatTimestampRelative
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.DispatchAmber
import com.example.ui.theme.DispatchAmberContainer
import com.example.ui.theme.KudosYellow
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer
import com.example.ui.viewmodel.EmployeeViewModel
import kotlinx.coroutines.delay
import org.osmdroid.util.GeoPoint

@Composable
fun EmployeeDashboardScreen(
    viewModel: EmployeeViewModel,
    fallbackEmail: String,
    onRetryActivation: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val telemetry by viewModel.trackingTelemetry.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(uiState) {
        val data = (uiState as? UiState.Success)?.data ?: return@LaunchedEffect
        viewModel.notifyNewOffers(context, data.notifications)
    }

    when (val s = uiState) {
        is UiState.Loading -> FullScreenLoading("Loading instructor dashboard…")
        is UiState.Error -> EmptyStatePanel(
            icon = Icons.Filled.Notifications,
            title = "Unable to load profile",
            description = s.message
        )
        is UiState.Success -> {
            val data = s.data
            val emp = data.employee
            if (emp == null || !emp.active) {
                PendingActivationScreen(
                    email = emp?.email ?: fallbackEmail,
                    isDisabled = emp != null && !emp.active,
                    onRetryCheck = onRetryActivation,
                    onSignOut = onSignOut
                )
            } else {
                EmployeeDashboardBody(
                    employee = emp,
                    ownLocation = data.ownLocation,
                    inquiries = data.inquiries,
                    notifications = data.notifications,
                    settings = data.settings,
                    trackingTelemetry = telemetry,
                    isBusy = isBusy,
                    isAdminPreview = false,
                    feedbackMessage = feedback,
                    onClearFeedback = { viewModel.clearFeedback() },
                    onExitAdminPreview = null,
                    onToggleDuty = { online, consent ->
                        viewModel.toggleDutyStatus(context, emp, online, consent)
                    },
                    onAcceptInquiry = { viewModel.acceptInquiry(it, emp) },
                    onRejectInquiry = { viewModel.rejectInquiry(it, emp, data.settings) },
                    onMarkCompleted = { viewModel.markCompleted(it, emp) },
                    onMarkNotificationRead = { viewModel.markNotificationRead(it) },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDashboardBody(
    employee: Employee,
    ownLocation: LiveLocation?,
    inquiries: List<Inquiry>,
    notifications: List<DispatchNotification>,
    settings: DispatchSettings,
    trackingTelemetry: TrackingTelemetry?,
    isBusy: Boolean,
    isAdminPreview: Boolean,
    feedbackMessage: String?,
    onClearFeedback: () -> Unit,
    onExitAdminPreview: (() -> Unit)?,
    onToggleDuty: (goOnline: Boolean, consentGranted: Boolean) -> Unit,
    onAcceptInquiry: (Inquiry) -> Unit,
    onRejectInquiry: (Inquiry) -> Unit,
    onMarkCompleted: (Inquiry) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showConsentDialog by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            snackbarHostState.showSnackbar(feedbackMessage)
            onClearFeedback()
        }
    }

    // Sequential runtime permission launchers (Google Play compliant)
    val backgroundPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onToggleDuty(true, true)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !LocationTrackingService.hasBackgroundLocationPermission(context)
        ) {
            backgroundPermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            onToggleDuty(true, true)
        }
    }

    val foregroundPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                !LocationTrackingService.hasBackgroundLocationPermission(context)
            ) {
                backgroundPermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            } else {
                onToggleDuty(true, true)
            }
        }
    }

    val pendingOffers = remember(inquiries) {
        inquiries.filter { it.parsedStatus == InquiryStatus.PENDING_ACCEPTANCE }
    }
    val activeAssigned = remember(inquiries) {
        inquiries.filter { it.parsedStatus == InquiryStatus.ASSIGNED }
    }
    val completedList = remember(inquiries) {
        inquiries.filter { it.parsedStatus == InquiryStatus.COMPLETED }
    }

    val isOnline = employee.parsedDutyStatus == DutyStatus.ONLINE
    val fresh = AllocationEngine.isLocationFresh(ownLocation, nowMillis, settings.locationFreshnessMinutes)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (isAdminPreview && onExitAdminPreview != null) {
                        IconButton(onClick = onExitAdminPreview) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Admin")
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.kudos_logo),
                            contentDescription = "Kudos Driving School logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .border(1.dp, KudosYellow.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                        )
                        Column {
                            Text(employee.fullName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                "${employee.parsedArea.displayName} · Shift ${employee.shiftStartHour}:00–${employee.shiftEndHour}:00",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isAdminPreview) {
                item {
                    Surface(
                        color = DispatchAmberContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Admin Test Mode: Simulating ${employee.fullName}'s instructor view.",
                            style = MaterialTheme.typography.labelMedium,
                            color = DispatchAmber,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Duty Switch & Live GPS Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isOnline) SignalGreenContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            if (isOnline) SignalGreen else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOnline) Icons.Filled.GpsFixed else Icons.Filled.GpsOff,
                                    contentDescription = null,
                                    tint = if (isOnline) SignalGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isOnline) "You are ONLINE" else "You are OFFLINE",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isOnline) SignalGreen else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = when {
                                            isAdminPreview && isOnline -> "Test location active"
                                            trackingTelemetry?.running == true -> trackingTelemetry.statusMessage
                                            ownLocation != null -> "Last GPS: ${formatTimestampRelative(ownLocation.updatedAt)}"
                                            else -> "GPS stopped · no location shared"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                            Switch(
                                checked = isOnline,
                                onCheckedChange = { checked ->
                                    if (!checked) {
                                        onToggleDuty(false, employee.consentGranted)
                                    } else {
                                        showConsentDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("employee_duty_switch")
                            )
                        }
                        if (isOnline) {
                            DutyStatusBadge(DutyStatus.ONLINE, stale = !fresh)
                        }
                    }
                }
            }

            // Embedded OpenStreetMap for instructor & active inquiry
            item {
                val mapFocus = activeAssigned.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                    ?: pendingOffers.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                    ?: ownLocation?.let { GeoPoint(it.latitude, it.longitude) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    DispatchOsmMap(
                        selectedArea = employee.parsedArea,
                        employees = listOf(employee),
                        locations = listOfNotNull(ownLocation),
                        inquiries = pendingOffers + activeAssigned,
                        freshnessMinutes = settings.locationFreshnessMinutes,
                        onMarkerSelected = {},
                        focusPoint = mapFocus,
                        focusZoom = 13.0,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // New Inquiry Offers (Accept / Reject)
            if (pendingOffers.isNotEmpty()) {
                item {
                    Text(
                        "New Inquiry Offers (${pendingOffers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = DispatchAmber
                    )
                }
                items(pendingOffers, key = { it.id }) { inq ->
                    val remainingSec = ((inq.offerExpiresAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
                    val mins = remainingSec / 60L
                    val secs = remainingSec % 60L
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, DispatchAmber, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Incoming Student Inquiry", style = MaterialTheme.typography.titleMedium)
                                Surface(color = DispatchAmberContainer, shape = RoundedCornerShape(50)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Timer, contentDescription = null, tint = DispatchAmber, modifier = Modifier.size(14.dp))
                                        Text(
                                            String.format(java.util.Locale.UK, "%d:%02d", mins, secs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DispatchAmber
                                        )
                                    }
                                }
                            }
                            Text("${inq.postcode} · ${inq.parsedArea.displayName}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            Text("Distance: ${AllocationEngine.formatDistance(inq.distanceKm)}", style = MaterialTheme.typography.bodyMedium)
                            if (inq.notes.isNotBlank()) {
                                Text("Notes: ${inq.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onAcceptInquiry(inq) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("accept_inquiry_button")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Accept", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = { onRejectInquiry(inq) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AlertRed),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("reject_inquiry_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, tint = AlertRed, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reject", color = AlertRed, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Assigned / Accepted Inquiries (authorized student contact details unlocked)
            item {
                Text("Assigned Inquiries (${activeAssigned.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (activeAssigned.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Inbox,
                        title = "No active bookings",
                        description = if (isOnline) "Stay Online with live GPS to receive the nearest student inquiry offers." else "Switch Online to start receiving inquiries in ${employee.parsedArea.displayName}."
                    )
                }
            } else {
                items(activeAssigned, key = { it.id }) { inq ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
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
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                InquiryStatusBadge(inq.parsedStatus, inq.urgent)
                            }
                            Text("${inq.address}, ${inq.postcode}", style = MaterialTheme.typography.bodyMedium)
                            if (inq.notes.isNotBlank()) {
                                Text("Notes: ${inq.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${inq.phone}"))
                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Call", maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = { onMarkCompleted(inq) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("mark_completed_button")
                                ) {
                                    Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Complete", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Completed History
            if (completedList.isNotEmpty()) {
                item {
                    Text("Completed (${completedList.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(completedList, key = { it.id }) { inq ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(inq.studentName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text("${inq.postcode} · ${inq.parsedArea.displayName}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = SignalGreen)
                        }
                    }
                }
            }

            // Recent notifications
            if (notifications.isNotEmpty()) {
                item { Text("Recent Alerts", style = MaterialTheme.typography.titleMedium) }
                items(notifications.take(5), key = { it.id }) { n ->
                    Surface(
                        onClick = { onMarkNotificationRead(n.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (n.read) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        else AlertRedContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall)
                            Text(n.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text("Authorised Working-Hours GPS") },
            text = {
                Text(
                    "While you switch Online, Kudos Driving School shares your GPS location in the foreground and background (with a persistent notification) solely so nearby student inquiries can be offered to you.\n\nTracking stops immediately when you switch Offline."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showConsentDialog = false
                    if (isAdminPreview) {
                        onToggleDuty(true, true)
                    } else if (!LocationTrackingService.hasForegroundLocationPermission(context)) {
                        foregroundPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onToggleDuty(true, true)
                    }
                }) {
                    Text("Agree & Go Online")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
