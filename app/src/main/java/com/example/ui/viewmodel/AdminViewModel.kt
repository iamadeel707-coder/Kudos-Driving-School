package com.example.ui.viewmodel

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AllocationEngine
import com.example.data.model.AllocationAction
import com.example.data.model.AllocationHistory
import com.example.data.model.ChatMessage
import com.example.data.model.DispatchNotification
import com.example.data.model.DispatchSettings
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryStatus
import com.example.data.model.LiveLocation
import com.example.data.model.ServiceArea
import com.example.data.model.TransmissionType
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.remote.DeliveryStatus
import com.example.data.remote.DispatchDeliveryReport
import com.example.data.remote.GmailAuthUiState
import com.example.data.remote.InstructorMessagingService
import com.example.data.remote.PostcodesRepository
import com.example.data.remote.ValidatedPostcode
import com.example.data.repository.DispatchAllocationRepository
import com.example.data.repository.DispatchRepository
import com.example.data.unwrapFirestoreErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminDashboardSnapshot(
    val employees: List<Employee> = emptyList(),
    val locations: List<LiveLocation> = emptyList(),
    val inquiries: List<Inquiry> = emptyList(),
    val history: List<AllocationHistory> = emptyList(),
    val settings: DispatchSettings = DispatchSettings(),
    val notifications: List<DispatchNotification> = emptyList()
) {
    val totalEmployees: Int get() = employees.size
    val onlineEmployees: Int
        get() = employees.count { it.active && it.parsedDutyStatus == DutyStatus.ONLINE }
    val freshOnlineEmployees: Int
        get() {
            val now = System.currentTimeMillis()
            val map = locations.associateBy { it.employeeId }
            return employees.count { emp ->
                emp.active && emp.parsedDutyStatus == DutyStatus.ONLINE &&
                    AllocationEngine.isLocationFresh(map[emp.id], now, settings.locationFreshnessMinutes)
            }
        }
    val offlineEmployees: Int get() = (totalEmployees - onlineEmployees).coerceAtLeast(0)
    val availableInquiries: Int
        get() = inquiries.count {
            it.parsedStatus == InquiryStatus.AVAILABLE || it.parsedStatus == InquiryStatus.PENDING_ACCEPTANCE
        }
    val assignedInquiries: Int
        get() = inquiries.count { it.parsedStatus == InquiryStatus.ASSIGNED }
    val completedInquiries: Int
        get() = inquiries.count { it.parsedStatus == InquiryStatus.COMPLETED }
    val rejectedInquiries: Int
        get() = inquiries.count { it.parsedStatus == InquiryStatus.REJECTED }
    val unallocatedInquiries: Int
        get() = inquiries.count { it.parsedStatus == InquiryStatus.UNALLOCATED }
    val unreadNotifications: Int
        get() = notifications.count { !it.read }
}

class AdminViewModel(
    private val repository: DispatchRepository,
    private val allocationRepo: DispatchAllocationRepository,
    private val postcodesRepo: PostcodesRepository,
    private val messagingService: InstructorMessagingService,
    val adminUid: String,
    val adminEmail: String = ""
) : ViewModel() {

    private val _selectedAreaFilter = MutableStateFlow<ServiceArea?>(null)
    val selectedAreaFilter: StateFlow<ServiceArea?> = _selectedAreaFilter.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _postcodeState = MutableStateFlow<UiState<ValidatedPostcode>?>(null)
    val postcodeState: StateFlow<UiState<ValidatedPostcode>?> = _postcodeState.asStateFlow()

    private val _simulatedEmployeeId = MutableStateFlow<String?>(null)
    val simulatedEmployeeId: StateFlow<String?> = _simulatedEmployeeId.asStateFlow()

    val gmailAuthState: StateFlow<GmailAuthUiState> = messagingService.gmailAuthState
    val isWhatsAppApiConfigured: Boolean get() = messagingService.isWhatsAppApiConfigured()

    private val _latestDeliveryReport = MutableStateFlow<DispatchDeliveryReport?>(null)
    val latestDeliveryReport: StateFlow<DispatchDeliveryReport?> = _latestDeliveryReport.asStateFlow()

    private val _showDeliverySheet = MutableStateFlow(false)
    val showDeliverySheet: StateFlow<Boolean> = _showDeliverySheet.asStateFlow()

    private val _pendingGmailConsentIntent = MutableStateFlow<PendingIntent?>(null)
    val pendingGmailConsentIntent: StateFlow<PendingIntent?> = _pendingGmailConsentIntent.asStateFlow()

    private sealed interface PendingGmailAction {
        data object TestEmail : PendingGmailAction
        data class InquiryEmail(
            val employeeName: String,
            val employeeEmail: String,
            val subject: String,
            val body: String
        ) : PendingGmailAction
    }

    private var pendingGmailAction: PendingGmailAction? = null

    val dashboardState: StateFlow<UiState<AdminDashboardSnapshot>> = combine(
        repository.observeAllEmployees(),
        repository.observeAllLiveLocations(),
        repository.observeAllInquiries(),
        repository.observeAllHistory(),
        repository.observeSettings(),
        repository.observeNotificationsForUser(adminUid)
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        AdminDashboardSnapshot(
            employees = args[0] as List<Employee>,
            locations = args[1] as List<LiveLocation>,
            inquiries = args[2] as List<Inquiry>,
            history = args[3] as List<AllocationHistory>,
            settings = args[4] as DispatchSettings,
            notifications = args[5] as List<DispatchNotification>
        )
    }
        .map<AdminDashboardSnapshot, UiState<AdminDashboardSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing admin dashboard", firestoreError ?: error)
            emit(UiState.Error(unwrapFirestoreErrorMessage(error, "Unable to load leads dashboard.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val chatMessages: StateFlow<List<ChatMessage>> = repository.observeTeamChatMessages()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing chat messages", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    init {
        startOfferTimeoutWatcher()
        viewModelScope.launch {
            messagingService.checkGmailConnectionSilently()
        }
    }

    /**
     * Periodically checks PENDING_ACCEPTANCE offers and automatically cascades expired ones
     * to the next nearest eligible instructor (and auto-sends WhatsApp + Gmail).
     */
    private fun startOfferTimeoutWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val snap = (dashboardState.value as? UiState.Success)?.data ?: continue
                if (!snap.settings.autoReassignEnabled) continue
                val now = System.currentTimeMillis()
                val expired = snap.inquiries.filter {
                    it.parsedStatus == InquiryStatus.PENDING_ACCEPTANCE &&
                        it.offerExpiresAtMillis in 1L until now &&
                        it.offeredEmployeeId.isNotBlank()
                }
                for (inq in expired) {
                    val emp = snap.employees.firstOrNull { it.id == inq.offeredEmployeeId } ?: continue
                    allocationRepo.rejectInquiry(
                        inquiry = inq,
                        employee = emp,
                        settings = snap.settings,
                        employees = snap.employees,
                        locations = snap.locations,
                        isAdminActing = true,
                        reasonAction = AllocationAction.TIMED_OUT,
                        onReassigned = { nextEmp, reassignedInq, distKm ->
                            dispatchInstructionsToInstructor(
                                employee = nextEmp,
                                inquiry = reassignedInq,
                                distanceKm = distKm,
                                timeoutMinutes = snap.settings.offerTimeoutMinutes,
                                openSheetOnActionNeeded = false
                            )
                        }
                    )
                }
            }
        }
    }

    private suspend fun dispatchInstructionsToInstructor(
        employee: Employee,
        inquiry: Inquiry,
        distanceKm: Double,
        timeoutMinutes: Long,
        openSheetOnActionNeeded: Boolean = true
    ): DispatchDeliveryReport {
        val report = messagingService.dispatchInquiryAssignment(
            employee = employee,
            inquiry = inquiry,
            distanceKm = distanceKm,
            timeoutMinutes = timeoutMinutes
        )
        _latestDeliveryReport.value = report
        if (report.emailResult.status == DeliveryStatus.NEEDS_AUTH && report.emailResult.pendingIntent != null) {
            pendingGmailAction = PendingGmailAction.InquiryEmail(
                employeeName = report.employeeName,
                employeeEmail = report.employeeEmail,
                subject = report.emailSubject,
                body = report.emailBody
            )
            // Immediately launch consent if this was a direct admin action so Gmail sends right after approval.
            if (openSheetOnActionNeeded) {
                _pendingGmailConsentIntent.value = report.emailResult.pendingIntent
            }
        }
        if (openSheetOnActionNeeded && report.needsUserAction) {
            _showDeliverySheet.value = true
        }
        return report
    }

    fun dismissDeliverySheet() {
        _showDeliverySheet.value = false
    }

    fun clearPendingGmailConsent() {
        _pendingGmailConsentIntent.value = null
    }

    fun connectGmail() {
        val currentReport = _latestDeliveryReport.value
        if (pendingGmailAction == null &&
            currentReport != null &&
            currentReport.emailResult.status != DeliveryStatus.SENT
        ) {
            pendingGmailAction = PendingGmailAction.InquiryEmail(
                employeeName = currentReport.employeeName,
                employeeEmail = currentReport.employeeEmail,
                subject = currentReport.emailSubject,
                body = currentReport.emailBody
            )
        }
        viewModelScope.launch {
            messagingService.requestGmailAuthorization()
                .onSuccess { pendingIntent ->
                    if (pendingIntent != null) {
                        _pendingGmailConsentIntent.value = pendingIntent
                    } else {
                        val queued = pendingGmailAction
                        if (queued != null) {
                            runPendingGmailAction(queued)
                        } else {
                            _feedbackMessage.value = "Gmail auto-send is connected and ready."
                        }
                    }
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not connect Gmail."
                }
        }
    }

    fun onGmailConsentResult(resultCode: Int, data: Intent?) {
        messagingService.handleGmailAuthorizationResult(resultCode, data)
            .onSuccess { ok ->
                if (ok) {
                    val queued = pendingGmailAction
                    if (queued != null) {
                        viewModelScope.launch { runPendingGmailAction(queued) }
                    } else {
                        _feedbackMessage.value = "Gmail connected! Inquiry instructions will now email automatically."
                    }
                } else {
                    pendingGmailAction = null
                    _feedbackMessage.value = messagingService.gmailAuthState.value.statusText
                }
            }
            .onFailure { err ->
                pendingGmailAction = null
                _feedbackMessage.value = err.message ?: "Gmail approval failed."
            }
    }

    private suspend fun runPendingGmailAction(action: PendingGmailAction) {
        pendingGmailAction = null
        _isBusy.value = true
        when (action) {
            is PendingGmailAction.TestEmail -> {
                if (adminEmail.isNotBlank()) {
                    val result = messagingService.sendTestEmail(adminEmail)
                    _feedbackMessage.value = result.message
                }
            }
            is PendingGmailAction.InquiryEmail -> {
                val result = messagingService.sendGmailMessage(
                    toEmail = action.employeeEmail,
                    subject = action.subject,
                    body = action.body
                )
                val current = _latestDeliveryReport.value
                if (current != null && current.employeeEmail == action.employeeEmail) {
                    val updated = current.copy(emailResult = result)
                    _latestDeliveryReport.value = updated
                    if (updated.allSent) {
                        _showDeliverySheet.value = false
                    }
                }
                _feedbackMessage.value = if (result.status == DeliveryStatus.SENT) {
                    "Gmail sent automatically to ${action.employeeName} (${action.employeeEmail})."
                } else {
                    result.message
                }
            }
        }
        _isBusy.value = false
    }

    fun retryLatestEmail() {
        val current = _latestDeliveryReport.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = messagingService.sendGmailMessage(
                toEmail = current.employeeEmail,
                subject = current.emailSubject,
                body = current.emailBody
            )
            if (result.status == DeliveryStatus.NEEDS_AUTH && result.pendingIntent != null) {
                pendingGmailAction = PendingGmailAction.InquiryEmail(
                    employeeName = current.employeeName,
                    employeeEmail = current.employeeEmail,
                    subject = current.emailSubject,
                    body = current.emailBody
                )
                _pendingGmailConsentIntent.value = result.pendingIntent
            }
            val updated = current.copy(emailResult = result)
            _latestDeliveryReport.value = updated
            if (updated.allSent) {
                _showDeliverySheet.value = false
            }
            _feedbackMessage.value = result.message
            _isBusy.value = false
        }
    }

    fun sendTestGmailToAdmin() {
        if (adminEmail.isBlank()) {
            _feedbackMessage.value = "No admin email available for test."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = messagingService.sendTestEmail(adminEmail)
            if (result.status == DeliveryStatus.NEEDS_AUTH && result.pendingIntent != null) {
                pendingGmailAction = PendingGmailAction.TestEmail
                _pendingGmailConsentIntent.value = result.pendingIntent
            }
            _feedbackMessage.value = result.message
            _isBusy.value = false
        }
    }

    fun resendInstructions(inquiry: Inquiry, employee: Employee) {
        val snap = (dashboardState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val report = dispatchInstructionsToInstructor(
                employee = employee,
                inquiry = inquiry,
                distanceKm = inquiry.distanceKm,
                timeoutMinutes = snap.settings.offerTimeoutMinutes,
                openSheetOnActionNeeded = true
            )
            if (report.allSent) {
                _feedbackMessage.value = "Resent to ${employee.fullName} · ${report.shortSummary()}"
            }
            _isBusy.value = false
        }
    }

    fun setAreaFilter(area: ServiceArea?) {
        _selectedAreaFilter.value = area
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearPostcodeValidation() {
        _postcodeState.value = null
    }

    fun startSimulatingEmployee(employeeId: String) {
        _simulatedEmployeeId.value = employeeId
    }

    fun stopSimulatingEmployee() {
        _simulatedEmployeeId.value = null
    }

    fun validatePostcode(rawPostcode: String) {
        viewModelScope.launch {
            _postcodeState.value = UiState.Loading
            postcodesRepo.validateAndGeocode(rawPostcode)
                .onSuccess { _postcodeState.value = UiState.Success(it) }
                .onFailure { _postcodeState.value = UiState.Error(it.message ?: "Invalid UK postcode.") }
        }
    }

    fun createInquiryAndAllocate(
        studentName: String,
        phone: String,
        address: String,
        validated: ValidatedPostcode,
        area: ServiceArea,
        notes: String,
        urgent: Boolean,
        onCreated: () -> Unit
    ) {
        val snap = (dashboardState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.createInquiryAndAutoAllocate(
                studentName = studentName,
                phone = phone,
                address = address,
                postcode = validated.formattedPostcode,
                area = area,
                adminDistrict = validated.adminDistrict,
                notes = notes,
                latitude = validated.latitude,
                longitude = validated.longitude,
                urgent = urgent,
                settings = snap.settings,
                employees = snap.employees,
                locations = snap.locations
            ).onSuccess { outcome ->
                _postcodeState.value = null
                onCreated()
                val candidate = outcome.offeredCandidate
                val inqSnap = outcome.inquirySnapshot
                if (candidate != null && inqSnap != null) {
                    val report = dispatchInstructionsToInstructor(
                        employee = candidate.employee,
                        inquiry = inqSnap,
                        distanceKm = candidate.distanceKm,
                        timeoutMinutes = snap.settings.offerTimeoutMinutes
                    )
                    _feedbackMessage.value = "${outcome.message} · ${report.shortSummary()}"
                } else {
                    _feedbackMessage.value = outcome.message
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to create inquiry."
            }
            _isBusy.value = false
        }
    }

    fun autoAllocateExisting(inquiry: Inquiry) {
        val snap = (dashboardState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.autoAllocateExistingInquiry(
                inquiry = inquiry,
                settings = snap.settings,
                employees = snap.employees,
                locations = snap.locations
            ).onSuccess { outcome ->
                val candidate = outcome.offeredCandidate
                val inqSnap = outcome.inquirySnapshot
                if (candidate != null && inqSnap != null) {
                    val report = dispatchInstructionsToInstructor(
                        employee = candidate.employee,
                        inquiry = inqSnap,
                        distanceKm = candidate.distanceKm,
                        timeoutMinutes = snap.settings.offerTimeoutMinutes
                    )
                    _feedbackMessage.value = "${outcome.message} · ${report.shortSummary()}"
                } else {
                    _feedbackMessage.value = outcome.message
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Allocation failed."
            }
            _isBusy.value = false
        }
    }

    fun manualReassign(inquiry: Inquiry, targetEmployee: Employee) {
        val snap = (dashboardState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.manualReassign(inquiry, targetEmployee, snap.locations, snap.settings)
                .onSuccess { outcome ->
                    val inqSnap = outcome.inquirySnapshot ?: inquiry
                    val distKm = outcome.offeredCandidate?.distanceKm ?: inquiry.distanceKm
                    val report = dispatchInstructionsToInstructor(
                        employee = targetEmployee,
                        inquiry = inqSnap,
                        distanceKm = distKm,
                        timeoutMinutes = snap.settings.offerTimeoutMinutes
                    )
                    _feedbackMessage.value = "${outcome.message} · ${report.shortSummary()}"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Reassignment failed."
                }
            _isBusy.value = false
        }
    }

    fun saveEmployee(
        existingId: String?,
        fullName: String,
        email: String,
        phone: String,
        area: ServiceArea,
        transmissionType: TransmissionType,
        vehicleReg: String,
        active: Boolean,
        shiftStartHour: Long,
        shiftEndHour: Long,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addEmployee(
                    fullName, email, phone, area, transmissionType, vehicleReg, shiftStartHour, shiftEndHour
                ).map { Unit }
            } else {
                repository.updateEmployee(
                    existingId, fullName, email, phone, area, transmissionType, vehicleReg, active, shiftStartHour, shiftEndHour
                )
            }
            result.onSuccess {
                _feedbackMessage.value = if (existingId.isNullOrBlank()) "Instructor account added." else "Instructor updated."
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save instructor."
            }
            _isBusy.value = false
        }
    }

    fun toggleEmployeeActive(employee: Employee) {
        viewModelScope.launch {
            repository.toggleEmployeeActive(employee.id, !employee.active)
                .onSuccess {
                    _feedbackMessage.value = if (!employee.active) "${employee.fullName} activated." else "${employee.fullName} disabled."
                }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Update failed." }
        }
    }

    fun deleteEmployee(employee: Employee) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteEmployee(employee.id)
                .onSuccess {
                    _feedbackMessage.value = "Deleted instructor ${employee.fullName}."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not delete instructor."
                }
            _isBusy.value = false
        }
    }

    fun deleteInquiry(inquiry: Inquiry) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteInquiry(inquiry.id)
                .onSuccess {
                    _feedbackMessage.value = "Deleted inquiry for ${inquiry.studentName}."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not delete inquiry."
                }
            _isBusy.value = false
        }
    }

    fun updateSettings(
        offerTimeoutMinutes: Long,
        locationFreshnessMinutes: Long,
        autoReassignEnabled: Boolean,
        maxRadiusKm: Double
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                offerTimeoutMinutes,
                locationFreshnessMinutes,
                autoReassignEnabled,
                maxRadiusKm
            ).onSuccess {
                _feedbackMessage.value = "Leads rules saved."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to save settings."
            }
        }
    }

    fun seedDemoData() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedDemoData()
                .onSuccess {
                    _feedbackMessage.value = "Loaded 10 demo instructors & sample UK inquiries."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Demo seed failed."
                }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    // Admin actions when testing Employee mode
    fun adminSimToggleDuty(employee: Employee, online: Boolean, consent: Boolean) {
        viewModelScope.launch {
            repository.updateEmployeeDutyStatus(
                employee = employee,
                dutyStatus = if (online) DutyStatus.ONLINE else DutyStatus.OFFLINE,
                consentGranted = consent,
                isAdminActing = true
            ).onSuccess {
                if (online) {
                    val snap = (dashboardState.value as? UiState.Success)?.data
                    val existingLoc = snap?.locations?.firstOrNull { it.employeeId == employee.id }
                    val lat = existingLoc?.latitude ?: employee.parsedArea.centerLat
                    val lng = existingLoc?.longitude ?: employee.parsedArea.centerLng
                    repository.updateLiveLocation(
                        employeeId = employee.id,
                        ownerUid = employee.userId,
                        fullName = employee.fullName,
                        area = employee.parsedArea,
                        dutyStatus = DutyStatus.ONLINE,
                        latitude = lat,
                        longitude = lng,
                        accuracyMeters = 10.0,
                        source = "ADMIN_TEST"
                    )
                }
                _feedbackMessage.value = "${employee.fullName} is now ${if (online) "Online" else "Offline"}."
            }.onFailure { err -> _feedbackMessage.value = err.message ?: "Failed to update status." }
        }
    }

    fun adminSimAcceptInquiry(inquiry: Inquiry, employee: Employee) {
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.acceptInquiryAtomic(inquiry.id, employee, isAdminActing = true)
                .onSuccess { _feedbackMessage.value = "${employee.fullName} accepted ${inquiry.studentName}." }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Accept failed." }
            _isBusy.value = false
        }
    }

    fun adminSimRejectInquiry(inquiry: Inquiry, employee: Employee) {
        val snap = (dashboardState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.rejectInquiry(
                inquiry = inquiry,
                employee = employee,
                settings = snap.settings,
                employees = snap.employees,
                locations = snap.locations,
                isAdminActing = true,
                onReassigned = { nextEmp, reassignedInq, distKm ->
                    dispatchInstructionsToInstructor(
                        employee = nextEmp,
                        inquiry = reassignedInq,
                        distanceKm = distKm,
                        timeoutMinutes = snap.settings.offerTimeoutMinutes,
                        openSheetOnActionNeeded = true
                    )
                }
            ).onSuccess { msg -> _feedbackMessage.value = msg }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Reject failed." }
            _isBusy.value = false
        }
    }

    fun adminSimCompleteInquiry(inquiry: Inquiry, employee: Employee) {
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.markCompleted(inquiry, employee)
                .onSuccess { _feedbackMessage.value = "Marked ${inquiry.studentName} as Completed." }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Complete failed." }
            _isBusy.value = false
        }
    }

    fun sendChatMessage(senderName: String, text: String) {
        viewModelScope.launch {
            repository.sendChatMessage(
                senderName = senderName,
                senderRole = UserRole.ADMIN,
                text = text
            ).onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not send message."
            }
        }
    }

    fun deleteChatMessage(message: ChatMessage) {
        if (message.id.isBlank()) return
        viewModelScope.launch {
            repository.deleteChatMessage(message.id)
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not delete message."
                }
        }
    }

    companion object {
        private const val TAG = "AdminViewModel"
    }
}
