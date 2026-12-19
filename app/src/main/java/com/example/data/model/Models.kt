package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    ADMIN, EMPLOYEE;
    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class ServiceArea(val displayName: String, val centerLat: Double, val centerLng: Double, val defaultZoom: Double) {
    BIRMINGHAM("Birmingham", 52.4862, -1.8904, 12.2),
    SOUTH_WEST_LONDON("South West London", 51.4545, -0.1947, 12.2);

    companion object {
        fun fromRaw(raw: String?): ServiceArea =
            entries.firstOrNull { it.name == raw } ?: BIRMINGHAM
    }
}

enum class DutyStatus(val displayName: String) {
    ONLINE("Online"),
    OFFLINE("Offline");

    companion object {
        fun fromRaw(raw: String?): DutyStatus =
            entries.firstOrNull { it.name == raw } ?: OFFLINE
    }
}

enum class TransmissionType(val displayName: String) {
    MANUAL("Manual"),
    AUTOMATIC("Automatic"),
    BOTH("Manual & Auto");

    companion object {
        fun fromRaw(raw: String?): TransmissionType =
            entries.firstOrNull { it.name == raw } ?: BOTH
    }
}

enum class InquiryStatus(val displayName: String) {
    AVAILABLE("Available"),
    PENDING_ACCEPTANCE("Pending Acceptance"),
    ASSIGNED("Assigned"),
    REJECTED("Rejected"),
    COMPLETED("Completed"),
    UNALLOCATED("Unallocated");

    companion object {
        fun fromRaw(raw: String?): InquiryStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class AllocationAction(val displayName: String) {
    CREATED("Created"),
    OFFERED("Offered"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected"),
    TIMED_OUT("Timed Out"),
    REASSIGNED("Reassigned"),
    COMPLETED("Completed"),
    UNALLOCATED("Unallocated");

    companion object {
        fun fromRaw(raw: String?): AllocationAction =
            entries.firstOrNull { it.name == raw } ?: CREATED
    }
}

enum class NotificationType {
    INQUIRY_OFFER,
    INQUIRY_ACCEPTED,
    INQUIRY_REJECTED,
    INQUIRY_COMPLETED,
    UNALLOCATED_ALERT,
    REASSIGNED;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: INQUIRY_OFFER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.EMPLOYEE.name,
    val employeeId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val area: String = ServiceArea.BIRMINGHAM.name,
    val transmissionType: String = TransmissionType.BOTH.name,
    val vehicleReg: String = "",
    val active: Boolean = true,
    val dutyStatus: String = DutyStatus.OFFLINE.name,
    val acceptingInquiries: Boolean = true,
    val consentGranted: Boolean = false,
    val shiftStartHour: Long = 8L,
    val shiftEndHour: Long = 20L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedArea: ServiceArea get() = ServiceArea.fromRaw(area)
    val parsedDutyStatus: DutyStatus get() = DutyStatus.fromRaw(dutyStatus)
    val parsedTransmission: TransmissionType get() = TransmissionType.fromRaw(transmissionType)
}

@Keep
@IgnoreExtraProperties
data class LiveLocation(
    @DocumentId val id: String = "",
    val employeeId: String = "",
    val ownerUid: String = "",
    val fullName: String = "",
    val area: String = ServiceArea.BIRMINGHAM.name,
    val dutyStatus: String = DutyStatus.OFFLINE.name,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val source: String = "GPS",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedArea: ServiceArea get() = ServiceArea.fromRaw(area)
    val parsedDutyStatus: DutyStatus get() = DutyStatus.fromRaw(dutyStatus)
}

@Keep
@IgnoreExtraProperties
data class Inquiry(
    @DocumentId val id: String = "",
    val studentName: String = "",
    val phone: String = "",
    val address: String = "",
    val postcode: String = "",
    val area: String = ServiceArea.BIRMINGHAM.name,
    val adminDistrict: String = "",
    val notes: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val status: String = InquiryStatus.AVAILABLE.name,
    val urgent: Boolean = false,
    val offeredEmployeeId: String = "",
    val offeredEmployeeUid: String = "",
    val assignedEmployeeId: String = "",
    val assignedEmployeeUid: String = "",
    val assignedEmployeeName: String = "",
    val distanceKm: Double = 0.0,
    val rejectedEmployeeIds: List<String> = emptyList(),
    val offerExpiresAtMillis: Long = 0L,
    val allocationTimeoutMinutes: Long = 5L,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedArea: ServiceArea get() = ServiceArea.fromRaw(area)
    val parsedStatus: InquiryStatus get() = InquiryStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AllocationHistory(
    @DocumentId val id: String = "",
    val inquiryId: String = "",
    val studentName: String = "",
    val postcode: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeUid: String = "",
    val action: String = AllocationAction.CREATED.name,
    val distanceKm: Double = 0.0,
    val details: String = "",
    val actorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedAction: AllocationAction get() = AllocationAction.fromRaw(action)
}

@Keep
@IgnoreExtraProperties
data class DispatchNotification(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val recipientEmployeeId: String = "",
    val inquiryId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = NotificationType.INQUIRY_OFFER.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class DispatchSettings(
    @DocumentId val id: String = "dispatch",
    val offerTimeoutMinutes: Long = 5L,
    val locationFreshnessMinutes: Long = 10L,
    val autoReassignEnabled: Boolean = true,
    val maxAllocationRadiusKm: Double = 35.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ResolvedSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val role: UserRole,
    val employeeRecord: Employee? = null,
    val isActivated: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "team",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.EMPLOYEE.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(senderRole)
}

enum class TeamFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    OFFLINE("Offline")
}

enum class InquiryFilterBucket(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    ASSIGNED("Assigned"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    UNALLOCATED("Unallocated");

    fun matches(status: InquiryStatus): Boolean = when (this) {
        ALL -> true
        PENDING -> status == InquiryStatus.AVAILABLE || status == InquiryStatus.PENDING_ACCEPTANCE
        ASSIGNED -> status == InquiryStatus.ASSIGNED
        COMPLETED -> status == InquiryStatus.COMPLETED
        REJECTED -> status == InquiryStatus.REJECTED
        UNALLOCATED -> status == InquiryStatus.UNALLOCATED
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
