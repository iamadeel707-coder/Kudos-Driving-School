package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.model.DispatchNotification
import com.example.data.model.DispatchSettings
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.LiveLocation
import com.example.data.model.NotificationType
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.repository.DispatchAllocationRepository
import com.example.data.repository.DispatchRepository
import com.example.data.unwrapFirestoreErrorMessage
import com.example.service.LocationTrackingService
import com.example.service.TrackingTelemetry
import com.example.util.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EmployeeDashboardSnapshot(
    val employee: Employee? = null,
    val ownLocation: LiveLocation? = null,
    val inquiries: List<Inquiry> = emptyList(),
    val notifications: List<DispatchNotification> = emptyList(),
    val settings: DispatchSettings = DispatchSettings()
)

class EmployeeViewModel(
    private val repository: DispatchRepository,
    private val allocationRepo: DispatchAllocationRepository,
    val currentUserId: String
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val trackingTelemetry: StateFlow<TrackingTelemetry> = LocationTrackingService.telemetry

    private val seenNotificationIds = mutableSetOf<String>()

    val state: StateFlow<UiState<EmployeeDashboardSnapshot>> = combine(
        repository.observeEmployeeByUid(currentUserId),
        repository.observeOwnLocation(currentUserId),
        repository.observeEmployeeInquiries(currentUserId),
        repository.observeNotificationsForUser(currentUserId),
        repository.observeSettings()
    ) { employee, ownLoc, inquiries, notifications, settings ->
        EmployeeDashboardSnapshot(
            employee = employee,
            ownLocation = ownLoc,
            inquiries = inquiries,
            notifications = notifications,
            settings = settings
        )
    }
        .map<EmployeeDashboardSnapshot, UiState<EmployeeDashboardSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing employee dashboard", firestoreError ?: error)
            emit(UiState.Error(unwrapFirestoreErrorMessage(error, "Unable to load instructor dashboard.")))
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

    fun notifyNewOffers(context: Context, notifications: List<DispatchNotification>) {
        for (notif in notifications) {
            if (!notif.read && notif.id.isNotBlank() && seenNotificationIds.add(notif.id)) {
                if (notif.parsedType == NotificationType.INQUIRY_OFFER || notif.parsedType == NotificationType.REASSIGNED) {
                    NotificationHelper.showDispatchAlert(
                        context = context,
                        notificationId = notif.id.hashCode(),
                        title = notif.title,
                        body = notif.body
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun toggleDutyStatus(
        context: Context,
        employee: Employee,
        goOnline: Boolean,
        consentGranted: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            if (goOnline && !LocationTrackingService.hasForegroundLocationPermission(context)) {
                _feedbackMessage.value = "Grant location permission before going Online."
                _isBusy.value = false
                return@launch
            }
            if (goOnline && !consentGranted) {
                _feedbackMessage.value = "Please confirm working-hours location tracking consent."
                _isBusy.value = false
                return@launch
            }

            repository.updateEmployeeDutyStatus(
                employee = employee,
                dutyStatus = if (goOnline) DutyStatus.ONLINE else DutyStatus.OFFLINE,
                consentGranted = consentGranted,
                isAdminActing = false
            ).onSuccess {
                if (goOnline) {
                    LocationTrackingService.start(
                        context = context,
                        employeeId = employee.id,
                        employeeName = employee.fullName,
                        ownerUid = currentUserId,
                        area = employee.parsedArea
                    )
                    _feedbackMessage.value = "You are now Online · live GPS service active."
                } else {
                    LocationTrackingService.stop(context)
                    _feedbackMessage.value = "You are now Offline · location tracking stopped."
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Failed to update duty status."
            }
            _isBusy.value = false
        }
    }

    fun acceptInquiry(inquiry: Inquiry, employee: Employee) {
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.acceptInquiryAtomic(inquiry.id, employee, isAdminActing = false)
                .onSuccess {
                    _feedbackMessage.value = "Inquiry accepted! Student contact details unlocked."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not accept inquiry."
                }
            _isBusy.value = false
        }
    }

    fun rejectInquiry(inquiry: Inquiry, employee: Employee, settings: DispatchSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.rejectInquiry(
                inquiry = inquiry,
                employee = employee,
                settings = settings,
                employees = emptyList(),
                locations = emptyList(),
                isAdminActing = false
            ).onSuccess { msg ->
                _feedbackMessage.value = msg
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not reject inquiry."
            }
            _isBusy.value = false
        }
    }

    fun markCompleted(inquiry: Inquiry, employee: Employee) {
        viewModelScope.launch {
            _isBusy.value = true
            allocationRepo.markCompleted(inquiry, employee)
                .onSuccess {
                    _feedbackMessage.value = "Inquiry marked as Completed."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not complete inquiry."
                }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun sendChatMessage(senderName: String, text: String) {
        viewModelScope.launch {
            repository.sendChatMessage(
                senderName = senderName,
                senderRole = UserRole.EMPLOYEE,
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
        private const val TAG = "EmployeeViewModel"
    }
}
