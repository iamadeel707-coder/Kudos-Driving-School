package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryFilterBucket
import com.example.data.model.TeamFilter
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FullScreenLoading
import com.example.ui.components.KudosWindowPopupBanner
import com.example.ui.components.LiveChatFloatingButton
import com.example.ui.components.LiveChatSheet
import com.example.ui.components.WindowPopupMessage
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.GeistMono
import com.example.ui.theme.KudosBlack
import com.example.ui.theme.KudosYellow
import com.example.ui.viewmodel.AdminViewModel

private enum class AdminTab(
    val label: String,
    val popupTitle: String,
    val popupSubtitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW("Overview", "Kudos Leads Centre", "Tap any card to open its section", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    MAP("Map", "Live Fleet Map", "Track instructors & student pins live", Icons.Filled.Map, Icons.Outlined.Map),
    INQUIRIES("Inquiries", "Student Inquiries", "Swipe left on any entry to delete", Icons.Filled.Inbox, Icons.Outlined.Inbox),
    TEAM("Team", "Instructor Team", "Swipe left on any instructor to delete", Icons.Filled.Groups, Icons.Outlined.Groups),
    RULES("Rules", "Rules & Messaging", "Configure auto-allocation, Gmail & WhatsApp", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHomeScreen(
    viewModel: AdminViewModel,
    adminName: String,
    onSignOut: () -> Unit
) {
    val dashboardUiState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val selectedArea by viewModel.selectedAreaFilter.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val postcodeState by viewModel.postcodeState.collectAsStateWithLifecycle()
    val simulatedEmpId by viewModel.simulatedEmployeeId.collectAsStateWithLifecycle()
    val gmailAuthState by viewModel.gmailAuthState.collectAsStateWithLifecycle()
    val latestDelivery by viewModel.latestDeliveryReport.collectAsStateWithLifecycle()
    val showDeliverySheet by viewModel.showDeliverySheet.collectAsStateWithLifecycle()
    val pendingGmailIntent by viewModel.pendingGmailConsentIntent.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val gmailConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onGmailConsentResult(result.resultCode, result.data)
    }
    LaunchedEffect(pendingGmailIntent) {
        val intent = pendingGmailIntent ?: return@LaunchedEffect
        viewModel.clearPendingGmailConsent()
        gmailConsentLauncher.launch(IntentSenderRequest.Builder(intent).build())
    }

    var currentTab by remember { mutableIntStateOf(0) }
    var teamFilter by remember { mutableStateOf(TeamFilter.ALL) }
    var inquiryFilter by remember { mutableStateOf(InquiryFilterBucket.ALL) }
    var showCreateInquiry by remember { mutableStateOf(false) }
    var showEmployeeDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var selectedInquiry by remember { mutableStateOf<Inquiry?>(null) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showLiveChat by remember { mutableStateOf(false) }
    var activePopup by remember { mutableStateOf<WindowPopupMessage?>(null) }
    var popupCounter by remember { mutableIntStateOf(1) }

    val triggerPopup: (String, String, ImageVector) -> Unit = { title, subtitle, icon ->
        popupCounter++
        activePopup = WindowPopupMessage(
            id = popupCounter.toLong(),
            title = title,
            subtitle = subtitle,
            icon = icon
        )
    }

    LaunchedEffect(Unit) {
        triggerPopup("Welcome back, $adminName!", "Kudos Driving School live leads ready", Icons.Filled.Dashboard)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    if (currentTab != 0 && simulatedEmpId == null) {
        BackHandler { currentTab = 0 }
    }

    // Admin Test-As-Employee preview mode
    val snapshot = (dashboardUiState as? UiState.Success)?.data
    if (simulatedEmpId != null && snapshot != null) {
        val emp = snapshot.employees.firstOrNull { it.id == simulatedEmpId }
        if (emp != null) {
            BackHandler { viewModel.stopSimulatingEmployee() }
            val empLocation = snapshot.locations.firstOrNull { it.employeeId == emp.id }
            val empInquiries = snapshot.inquiries.filter {
                it.offeredEmployeeId == emp.id || it.assignedEmployeeId == emp.id
            }
            EmployeeDashboardBody(
                employee = emp,
                ownLocation = empLocation,
                inquiries = empInquiries,
                notifications = emptyList(),
                settings = snapshot.settings,
                trackingTelemetry = null,
                chatMessages = chatMessages,
                currentUserId = viewModel.adminUid,
                isBusy = isBusy,
                isAdminPreview = true,
                feedbackMessage = feedback,
                onClearFeedback = { viewModel.clearFeedback() },
                onExitAdminPreview = { viewModel.stopSimulatingEmployee() },
                onToggleDuty = { online, consent -> viewModel.adminSimToggleDuty(emp, online, consent) },
                onAcceptInquiry = { inq -> viewModel.adminSimAcceptInquiry(inq, emp) },
                onRejectInquiry = { inq -> viewModel.adminSimRejectInquiry(inq, emp) },
                onMarkCompleted = { inq -> viewModel.adminSimCompleteInquiry(inq, emp) },
                onMarkNotificationRead = {},
                onSendChatMessage = { text -> viewModel.sendChatMessage(adminName, text) },
                onDeleteChatMessage = { msg -> viewModel.deleteChatMessage(msg) },
                onSignOut = onSignOut
            )
            return
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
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
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .border(1.dp, KudosYellow.copy(alpha = 0.7f), RoundedCornerShape(11.dp))
                            )
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Admin · $adminName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            showNotificationsSheet = true
                            triggerPopup("Leads Notifications", "Recent accept, reject & completion events", Icons.Filled.Notifications)
                        }) {
                            val unread = snapshot?.unreadNotifications ?: 0
                            BadgedBox(
                                badge = {
                                    if (unread > 0) {
                                        Badge { Text(unread.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("admin_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentTab == AdminTab.INQUIRIES.ordinal) {
                    FloatingActionButton(
                        onClick = {
                            viewModel.clearPostcodeValidation()
                            showCreateInquiry = true
                            triggerPopup("New Student Inquiry", "Enter details & look up UK postcode", Icons.Filled.Add)
                        },
                        containerColor = KudosYellow,
                        contentColor = KudosBlack,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_new_inquiry")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Create New Inquiry")
                    }
                }
                LiveChatFloatingButton(
                    messageCount = chatMessages.size,
                    onClick = {
                        showLiveChat = true
                        triggerPopup("Kudos Live Chat", "Instant messaging with all instructors", Icons.Filled.ChatBubble)
                    }
                )
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    AdminTab.entries.forEachIndexed { index, tab ->
                        val selected = currentTab == index
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentTab != index) {
                                    currentTab = index
                                    triggerPopup(tab.popupTitle, tab.popupSubtitle, tab.selectedIcon)
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = dashboardUiState) {
                is UiState.Loading -> FullScreenLoading("Syncing live fleet data…")
                is UiState.Error -> EmptyStatePanel(
                    icon = Icons.Filled.Notifications,
                    title = "Could not load dashboard",
                    description = state.message
                )
                is UiState.Success -> {
                    val data = state.data
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(240)) { dir * it / 5 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(200)) { -dir * it / 5 } + fadeOut(tween(160)))
                        },
                        label = "admin_tab_transition"
                    ) { tabIdx ->
                        when (AdminTab.entries[tabIdx]) {
                            AdminTab.OVERVIEW -> AdminOverviewTab(
                                snapshot = data,
                                isBusy = isBusy,
                                onCreateInquiryClick = {
                                    viewModel.clearPostcodeValidation()
                                    showCreateInquiry = true
                                    triggerPopup("New Student Inquiry", "Validate postcode & auto-assign", Icons.Filled.Add)
                                },
                                onSeedDemoClick = { viewModel.seedDemoData() },
                                onOpenInquiry = {
                                    selectedInquiry = it
                                    triggerPopup("Inquiry Details", "${it.studentName} · ${it.postcode}", Icons.Filled.Inbox)
                                },
                                onJumpToMap = {
                                    currentTab = AdminTab.MAP.ordinal
                                    triggerPopup(AdminTab.MAP.popupTitle, AdminTab.MAP.popupSubtitle, AdminTab.MAP.selectedIcon)
                                },
                                onOpenTeamFilter = { filter ->
                                    teamFilter = filter
                                    currentTab = AdminTab.TEAM.ordinal
                                    triggerPopup(
                                        "${filter.label} Instructors",
                                        "Showing ${filter.label.lowercase()} driving instructors",
                                        Icons.Filled.Groups
                                    )
                                },
                                onOpenInquiryFilter = { bucket ->
                                    inquiryFilter = bucket
                                    currentTab = AdminTab.INQUIRIES.ordinal
                                    triggerPopup(
                                        "${bucket.label} Inquiries",
                                        "Filtered to ${bucket.label.lowercase()} student leads",
                                        Icons.Filled.Inbox
                                    )
                                }
                            )
                            AdminTab.MAP -> AdminLiveMapTab(
                                snapshot = data,
                                selectedArea = selectedArea,
                                onAreaSelected = { viewModel.setAreaFilter(it) },
                                onOpenInquiry = {
                                    selectedInquiry = it
                                    triggerPopup("Inquiry Details", "${it.studentName} · ${it.postcode}", Icons.Filled.Inbox)
                                }
                            )
                            AdminTab.INQUIRIES -> AdminInquiriesTab(
                                snapshot = data,
                                selectedFilter = inquiryFilter,
                                onFilterSelected = { inquiryFilter = it },
                                onCreateInquiryClick = {
                                    viewModel.clearPostcodeValidation()
                                    showCreateInquiry = true
                                    triggerPopup("New Student Inquiry", "Validate postcode & auto-assign", Icons.Filled.Add)
                                },
                                onOpenInquiry = {
                                    selectedInquiry = it
                                    triggerPopup("Inquiry Details", "${it.studentName} · ${it.postcode}", Icons.Filled.Inbox)
                                },
                                onDeleteInquiry = { inq ->
                                    viewModel.deleteInquiry(inq)
                                    triggerPopup("Entry Removed", "Deleted ${inq.studentName}", Icons.Filled.Inbox)
                                }
                            )
                            AdminTab.TEAM -> AdminEmployeesTab(
                                snapshot = data,
                                selectedFilter = teamFilter,
                                onFilterSelected = { teamFilter = it },
                                onAddEmployee = {
                                    editingEmployee = null
                                    showEmployeeDialog = true
                                    triggerPopup("Add Instructor", "Create a new Kudos instructor profile", Icons.Filled.Groups)
                                },
                                onEditEmployee = {
                                    editingEmployee = it
                                    showEmployeeDialog = true
                                    triggerPopup("Edit Instructor", it.fullName, Icons.Filled.Groups)
                                },
                                onToggleActive = { viewModel.toggleEmployeeActive(it) },
                                onDeleteEmployee = { emp ->
                                    viewModel.deleteEmployee(emp)
                                    triggerPopup("Instructor Removed", "Deleted ${emp.fullName}", Icons.Filled.Groups)
                                },
                                onTestAsEmployee = {
                                    viewModel.startSimulatingEmployee(it.id)
                                    triggerPopup("Instructor Preview", "Viewing app as ${it.fullName}", Icons.Filled.Groups)
                                }
                            )
                            AdminTab.RULES -> AdminSettingsTab(
                                settings = data.settings,
                                gmailAuthState = gmailAuthState,
                                isWhatsAppApiConfigured = viewModel.isWhatsAppApiConfigured,
                                adminEmail = viewModel.adminEmail,
                                latestDelivery = latestDelivery,
                                isBusy = isBusy,
                                onConnectGmail = { viewModel.connectGmail() },
                                onSendTestEmail = { viewModel.sendTestGmailToAdmin() },
                                onSave = { timeout, freshness, auto, radius ->
                                    viewModel.updateSettings(timeout, freshness, auto, radius)
                                }
                            )
                        }
                    }
                }
            }
            KudosWindowPopupBanner(
                popup = activePopup,
                onDismiss = { activePopup = null },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    if (showLiveChat) {
        LiveChatSheet(
            messages = chatMessages,
            currentUserId = viewModel.adminUid,
            currentUserRole = UserRole.ADMIN,
            onSendMessage = { text -> viewModel.sendChatMessage(adminName, text) },
            onDeleteMessage = { msg -> viewModel.deleteChatMessage(msg) },
            onDismiss = { showLiveChat = false }
        )
    }

    if (showCreateInquiry) {
        CreateInquirySheet(
            postcodeState = postcodeState,
            isBusy = isBusy,
            onValidatePostcode = { viewModel.validatePostcode(it) },
            onClearPostcode = { viewModel.clearPostcodeValidation() },
            onSubmit = { name, phone, address, validated, area, notes, urgent ->
                viewModel.createInquiryAndAllocate(
                    studentName = name,
                    phone = phone,
                    address = address,
                    validated = validated,
                    area = area,
                    notes = notes,
                    urgent = urgent,
                    onCreated = { showCreateInquiry = false }
                )
            },
            onDismiss = { showCreateInquiry = false }
        )
    }

    if (showEmployeeDialog) {
        AddEditEmployeeSheet(
            existing = editingEmployee,
            isBusy = isBusy,
            onSave = { id, name, email, phone, area, trans, reg, active, start, end ->
                viewModel.saveEmployee(id, name, email, phone, area, trans, reg, active, start, end) {
                    showEmployeeDialog = false
                }
            },
            onDismiss = { showEmployeeDialog = false }
        )
    }

    val openInq = selectedInquiry
    if (openInq != null && snapshot != null) {
        val latestInq = snapshot.inquiries.firstOrNull { it.id == openInq.id } ?: openInq
        InquiryDetailSheet(
            inquiry = latestInq,
            employees = snapshot.employees,
            locations = snapshot.locations,
            history = snapshot.history,
            timeoutMinutes = snapshot.settings.offerTimeoutMinutes,
            isBusy = isBusy,
            onAutoAllocate = { viewModel.autoAllocateExisting(latestInq) },
            onManualReassign = { emp -> viewModel.manualReassign(latestInq, emp) },
            onResendInstructions = { emp -> viewModel.resendInstructions(latestInq, emp) },
            onDismiss = { selectedInquiry = null }
        )
    }

    val deliveryReport = latestDelivery
    if (showDeliverySheet && deliveryReport != null) {
        DeliveryStatusSheet(
            report = deliveryReport,
            isBusy = isBusy,
            onConnectGmail = { viewModel.connectGmail() },
            onRetryEmail = { viewModel.retryLatestEmail() },
            onOpenWhatsApp = {
                com.example.data.remote.InstructorMessagingService.openWhatsAppChat(
                    context,
                    deliveryReport.employeePhone,
                    deliveryReport.whatsappMessage
                )
            },
            onOpenGmail = {
                com.example.data.remote.InstructorMessagingService.openGmailCompose(
                    context,
                    deliveryReport.employeeEmail,
                    deliveryReport.emailSubject,
                    deliveryReport.emailBody
                )
            },
            onDismiss = { viewModel.dismissDeliverySheet() }
        )
    }

    if (showNotificationsSheet && snapshot != null) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Leads Notifications", style = MaterialTheme.typography.headlineSmall)
                if (snapshot.notifications.isEmpty()) {
                    Text(
                        "No notifications yet. Events appear here when instructors accept, reject, or complete inquiries.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    snapshot.notifications.take(25).forEach { notif ->
                        Surface(
                            onClick = { viewModel.markNotificationRead(notif.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (notif.read) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(notif.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                    Text(
                                        formatTimeShort(notif.createdAt),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = GeistMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
