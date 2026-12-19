package com.example.data.repository

import com.example.data.AllocationCandidate
import com.example.data.AllocationEngine
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.AllocationAction
import com.example.data.model.DispatchSettings
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryStatus
import com.example.data.model.LiveLocation
import com.example.data.model.NotificationType
import com.example.data.model.ServiceArea
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class AllocationOutcome(
    val inquiryId: String,
    val status: InquiryStatus,
    val offeredCandidate: AllocationCandidate? = null,
    val message: String,
    val inquirySnapshot: Inquiry? = null
)

/**
 * Atomic inquiry creation, nearest-instructor selection, acceptance locking,
 * rejection cascade, timeout reassignment, and completion audit trail.
 */
class DispatchAllocationRepository(
    private val baseRepo: DispatchRepository
) {
    private val db get() = baseRepo.db

    suspend fun createInquiryAndAutoAllocate(
        studentName: String,
        phone: String,
        address: String,
        postcode: String,
        area: ServiceArea,
        adminDistrict: String,
        notes: String,
        latitude: Double,
        longitude: Double,
        urgent: Boolean,
        settings: DispatchSettings,
        employees: List<Employee>,
        locations: List<LiveLocation>
    ): Result<AllocationOutcome> {
        val cleanName = studentName.trim()
        val cleanPhone = phone.trim()
        val cleanAddress = address.trim()
        val cleanPostcode = postcode.trim().uppercase()
        val inqRef = db.collection("inquiries").document()

        return try {
            val adminUid = baseRepo.requireUserId()
            require(cleanName.length >= 2) { "Enter student full name." }
            require(cleanPhone.length >= 5) { "Enter a valid phone number." }
            require(cleanAddress.length >= 3) { "Enter full street address." }
            require(cleanPostcode.length >= 4) { "Validate a UK postcode first." }

            val candidate = AllocationEngine.rankEligibleCandidates(
                inquiryLat = latitude,
                inquiryLng = longitude,
                inquiryArea = area,
                employees = employees,
                locationsByEmployeeId = locations.associateBy { it.employeeId },
                excludedEmployeeIds = emptySet(),
                nowMillis = System.currentTimeMillis(),
                freshnessMinutes = settings.locationFreshnessMinutes,
                maxRadiusKm = settings.maxAllocationRadiusKm,
                requireSameArea = true
            ).firstOrNull()

            val timeoutMins = settings.offerTimeoutMinutes.coerceIn(1, 60)
            val expiresAt = if (candidate != null) System.currentTimeMillis() + timeoutMins * 60_000L else 0L
            val initialStatus = if (candidate != null) InquiryStatus.PENDING_ACCEPTANCE else InquiryStatus.UNALLOCATED

            val payload = mapOf(
                "studentName" to cleanName.take(120),
                "phone" to cleanPhone.take(30),
                "address" to cleanAddress.take(240),
                "postcode" to cleanPostcode.take(16),
                "area" to area.name,
                "adminDistrict" to adminDistrict.take(120),
                "notes" to notes.trim().take(600),
                "latitude" to latitude,
                "longitude" to longitude,
                "status" to initialStatus.name,
                "urgent" to urgent,
                "offeredEmployeeId" to (candidate?.employee?.id ?: ""),
                "offeredEmployeeUid" to (candidate?.employee?.userId ?: ""),
                "assignedEmployeeId" to "",
                "assignedEmployeeUid" to "",
                "assignedEmployeeName" to "",
                "distanceKm" to (candidate?.distanceKm ?: 0.0),
                "rejectedEmployeeIds" to emptyList<String>(),
                "offerExpiresAtMillis" to expiresAt,
                "allocationTimeoutMinutes" to timeoutMins,
                "createdByUid" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            inqRef.set(payload).await()

            appendHistory(
                inquiryId = inqRef.id,
                studentName = cleanName,
                postcode = cleanPostcode,
                employeeId = "",
                employeeName = "",
                employeeUid = "",
                action = AllocationAction.CREATED,
                distanceKm = 0.0,
                details = "Inquiry created for ${area.displayName}",
                actorUid = adminUid
            )

            if (candidate != null) {
                appendHistory(
                    inquiryId = inqRef.id,
                    studentName = cleanName,
                    postcode = cleanPostcode,
                    employeeId = candidate.employee.id,
                    employeeName = candidate.employee.fullName,
                    employeeUid = candidate.employee.userId,
                    action = AllocationAction.OFFERED,
                    distanceKm = candidate.distanceKm,
                    details = "Offered to nearest eligible instructor (${AllocationEngine.formatDistance(candidate.distanceKm)})",
                    actorUid = adminUid
                )
                if (candidate.employee.userId.isNotBlank()) {
                    baseRepo.sendNotification(
                        recipientUid = candidate.employee.userId,
                        recipientEmployeeId = candidate.employee.id,
                        inquiryId = inqRef.id,
                        title = "New Inquiry Offer · $cleanPostcode",
                        body = "$cleanName is ${AllocationEngine.formatDistance(candidate.distanceKm)} away. Respond within ${timeoutMins}m.",
                        type = NotificationType.INQUIRY_OFFER
                    )
                }
                val createdInquiry = Inquiry(
                    id = inqRef.id,
                    studentName = cleanName.take(120),
                    phone = cleanPhone.take(30),
                    address = cleanAddress.take(240),
                    postcode = cleanPostcode.take(16),
                    area = area.name,
                    adminDistrict = adminDistrict.take(120),
                    notes = notes.trim().take(600),
                    latitude = latitude,
                    longitude = longitude,
                    status = initialStatus.name,
                    urgent = urgent,
                    offeredEmployeeId = candidate.employee.id,
                    offeredEmployeeUid = candidate.employee.userId,
                    distanceKm = candidate.distanceKm,
                    offerExpiresAtMillis = expiresAt,
                    allocationTimeoutMinutes = timeoutMins,
                    createdByUid = adminUid
                )
                Result.success(
                    AllocationOutcome(
                        inquiryId = inqRef.id,
                        status = InquiryStatus.PENDING_ACCEPTANCE,
                        offeredCandidate = candidate,
                        message = "Offered to ${candidate.employee.fullName} (${AllocationEngine.formatDistance(candidate.distanceKm)})",
                        inquirySnapshot = createdInquiry
                    )
                )
            } else {
                appendHistory(
                    inquiryId = inqRef.id,
                    studentName = cleanName,
                    postcode = cleanPostcode,
                    employeeId = "",
                    employeeName = "",
                    employeeUid = "",
                    action = AllocationAction.UNALLOCATED,
                    distanceKm = 0.0,
                    details = "No online instructor with fresh GPS available in ${area.displayName}",
                    actorUid = adminUid
                )
                baseRepo.sendNotification(
                    recipientUid = adminUid,
                    recipientEmployeeId = "admin",
                    inquiryId = inqRef.id,
                    title = "Unallocated Inquiry · $cleanPostcode",
                    body = "No eligible instructor with fresh GPS found for $cleanName in ${area.displayName}.",
                    type = NotificationType.UNALLOCATED_ALERT
                )
                Result.success(
                    AllocationOutcome(
                        inquiryId = inqRef.id,
                        status = InquiryStatus.UNALLOCATED,
                        offeredCandidate = null,
                        message = "Saved to Unallocated — no online instructor with fresh GPS found."
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, inqRef.path)
            Result.failure(e)
        }
    }

    /**
     * Uses a Firestore atomic transaction to prevent duplicate bookings.
     * Fails cleanly if another instructor already accepted or if the offer changed.
     */
    suspend fun acceptInquiryAtomic(
        inquiryId: String,
        employee: Employee,
        isAdminActing: Boolean = false
    ): Result<Unit> {
        val docRef = db.collection("inquiries").document(inquiryId)
        return try {
            val actorUid = baseRepo.requireUserId()
            val targetUid = if (isAdminActing) employee.userId else actorUid

            val acceptedSnap = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val current = snap.toObject(Inquiry::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Inquiry no longer exists.")

                if (current.parsedStatus == InquiryStatus.ASSIGNED && current.assignedEmployeeId.isNotBlank()) {
                    throw IllegalStateException("Already booked by ${current.assignedEmployeeName}. Duplicate booking prevented.")
                }
                if (current.parsedStatus != InquiryStatus.PENDING_ACCEPTANCE) {
                    throw IllegalStateException("This inquiry is no longer pending acceptance (${current.parsedStatus.displayName}).")
                }
                if (current.offeredEmployeeId != employee.id) {
                    throw IllegalStateException("This inquiry is currently offered to a different instructor.")
                }

                tx.update(
                    docRef,
                    mapOf(
                        "status" to InquiryStatus.ASSIGNED.name,
                        "assignedEmployeeId" to employee.id,
                        "assignedEmployeeUid" to targetUid,
                        "assignedEmployeeName" to employee.fullName,
                        "offeredEmployeeId" to "",
                        "offeredEmployeeUid" to "",
                        "offerExpiresAtMillis" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                current
            }.await()

            appendHistory(
                inquiryId = inquiryId,
                studentName = acceptedSnap.studentName,
                postcode = acceptedSnap.postcode,
                employeeId = employee.id,
                employeeName = employee.fullName,
                employeeUid = actorUid,
                action = AllocationAction.ACCEPTED,
                distanceKm = acceptedSnap.distanceKm,
                details = "Accepted atomically by ${employee.fullName}",
                actorUid = actorUid
            )
            if (acceptedSnap.createdByUid.isNotBlank()) {
                baseRepo.sendNotification(
                    recipientUid = acceptedSnap.createdByUid,
                    recipientEmployeeId = "admin",
                    inquiryId = inquiryId,
                    title = "Inquiry Accepted · ${acceptedSnap.postcode}",
                    body = "${employee.fullName} accepted ${acceptedSnap.studentName}.",
                    type = NotificationType.INQUIRY_ACCEPTED
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Rejects an offered inquiry and (when admin acts or auto-reassign runs) immediately offers to the next nearest eligible instructor.
     */
    suspend fun rejectInquiry(
        inquiry: Inquiry,
        employee: Employee,
        settings: DispatchSettings,
        employees: List<Employee>,
        locations: List<LiveLocation>,
        isAdminActing: Boolean = false,
        reasonAction: AllocationAction = AllocationAction.REJECTED,
        onReassigned: (suspend (Employee, Inquiry, Double) -> Unit)? = null
    ): Result<String> {
        val docRef = db.collection("inquiries").document(inquiry.id)
        return try {
            val actorUid = baseRepo.requireUserId()
            val updatedRejected = (inquiry.rejectedEmployeeIds + employee.id).distinct().takeLast(25)

            if (!isAdminActing) {
                // Employee-scoped update strictly matches Firestore rule branch
                docRef.update(
                    mapOf(
                        "status" to InquiryStatus.REJECTED.name,
                        "offeredEmployeeId" to "",
                        "offeredEmployeeUid" to "",
                        "offerExpiresAtMillis" to 0L,
                        "rejectedEmployeeIds" to updatedRejected,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                appendHistory(
                    inquiryId = inquiry.id,
                    studentName = inquiry.studentName,
                    postcode = inquiry.postcode,
                    employeeId = employee.id,
                    employeeName = employee.fullName,
                    employeeUid = actorUid,
                    action = reasonAction,
                    distanceKm = inquiry.distanceKm,
                    details = "${employee.fullName} ${reasonAction.displayName.lowercase()} this offer",
                    actorUid = actorUid
                )
                if (inquiry.createdByUid.isNotBlank()) {
                    baseRepo.sendNotification(
                        recipientUid = inquiry.createdByUid,
                        recipientEmployeeId = "admin",
                        inquiryId = inquiry.id,
                        title = "Inquiry Rejected · ${inquiry.postcode}",
                        body = "${employee.fullName} declined ${inquiry.studentName}. Ready for reassignment.",
                        type = NotificationType.INQUIRY_REJECTED
                    )
                }
                return Result.success("Offer declined and returned for automatic reassignment.")
            }

            // Admin path: immediately cascade to the next nearest eligible employee!
            val nextCandidate = if (settings.autoReassignEnabled) {
                AllocationEngine.selectNearestEligible(
                    inquiry = inquiry.copy(rejectedEmployeeIds = updatedRejected),
                    employees = employees,
                    locations = locations,
                    additionalExcludedIds = setOf(employee.id),
                    nowMillis = System.currentTimeMillis(),
                    freshnessMinutes = settings.locationFreshnessMinutes,
                    maxRadiusKm = settings.maxAllocationRadiusKm
                )
            } else null

            appendHistory(
                inquiryId = inquiry.id,
                studentName = inquiry.studentName,
                postcode = inquiry.postcode,
                employeeId = employee.id,
                employeeName = employee.fullName,
                employeeUid = employee.userId,
                action = reasonAction,
                distanceKm = inquiry.distanceKm,
                details = "${employee.fullName} ${reasonAction.displayName.lowercase()}",
                actorUid = actorUid
            )

            if (nextCandidate != null) {
                val timeoutMins = settings.offerTimeoutMinutes.coerceIn(1, 60)
                docRef.update(
                    mapOf(
                        "status" to InquiryStatus.PENDING_ACCEPTANCE.name,
                        "offeredEmployeeId" to nextCandidate.employee.id,
                        "offeredEmployeeUid" to nextCandidate.employee.userId,
                        "assignedEmployeeId" to "",
                        "assignedEmployeeUid" to "",
                        "assignedEmployeeName" to "",
                        "distanceKm" to nextCandidate.distanceKm,
                        "rejectedEmployeeIds" to updatedRejected,
                        "offerExpiresAtMillis" to (System.currentTimeMillis() + timeoutMins * 60_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                appendHistory(
                    inquiryId = inquiry.id,
                    studentName = inquiry.studentName,
                    postcode = inquiry.postcode,
                    employeeId = nextCandidate.employee.id,
                    employeeName = nextCandidate.employee.fullName,
                    employeeUid = nextCandidate.employee.userId,
                    action = AllocationAction.REASSIGNED,
                    distanceKm = nextCandidate.distanceKm,
                    details = "Auto-offered to next nearest instructor (${AllocationEngine.formatDistance(nextCandidate.distanceKm)})",
                    actorUid = actorUid
                )
                if (nextCandidate.employee.userId.isNotBlank()) {
                    baseRepo.sendNotification(
                        recipientUid = nextCandidate.employee.userId,
                        recipientEmployeeId = nextCandidate.employee.id,
                        inquiryId = inquiry.id,
                        title = "Reassigned Offer · ${inquiry.postcode}",
                        body = "${inquiry.studentName} (${AllocationEngine.formatDistance(nextCandidate.distanceKm)}) offered to you.",
                        type = NotificationType.REASSIGNED
                    )
                }
                val reassignedInq = inquiry.copy(
                    status = InquiryStatus.PENDING_ACCEPTANCE.name,
                    offeredEmployeeId = nextCandidate.employee.id,
                    offeredEmployeeUid = nextCandidate.employee.userId,
                    distanceKm = nextCandidate.distanceKm,
                    rejectedEmployeeIds = updatedRejected,
                    allocationTimeoutMinutes = timeoutMins
                )
                onReassigned?.invoke(nextCandidate.employee, reassignedInq, nextCandidate.distanceKm)
                Result.success("Reassigned to ${nextCandidate.employee.fullName} (${AllocationEngine.formatDistance(nextCandidate.distanceKm)})")
            } else {
                docRef.update(
                    mapOf(
                        "status" to InquiryStatus.UNALLOCATED.name,
                        "offeredEmployeeId" to "",
                        "offeredEmployeeUid" to "",
                        "offerExpiresAtMillis" to 0L,
                        "rejectedEmployeeIds" to updatedRejected,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                appendHistory(
                    inquiryId = inquiry.id,
                    studentName = inquiry.studentName,
                    postcode = inquiry.postcode,
                    employeeId = "",
                    employeeName = "",
                    employeeUid = "",
                    action = AllocationAction.UNALLOCATED,
                    distanceKm = 0.0,
                    details = "All eligible instructors rejected or unavailable — returned to Admin",
                    actorUid = actorUid
                )
                Result.success("No other eligible instructor available. Moved to Unallocated.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun autoAllocateExistingInquiry(
        inquiry: Inquiry,
        settings: DispatchSettings,
        employees: List<Employee>,
        locations: List<LiveLocation>
    ): Result<AllocationOutcome> {
        val docRef = db.collection("inquiries").document(inquiry.id)
        return try {
            val adminUid = baseRepo.requireUserId()
            val candidate = AllocationEngine.selectNearestEligible(
                inquiry = inquiry,
                employees = employees,
                locations = locations,
                nowMillis = System.currentTimeMillis(),
                freshnessMinutes = settings.locationFreshnessMinutes,
                maxRadiusKm = settings.maxAllocationRadiusKm
            ) ?: return Result.failure(
                IllegalStateException("No online instructor with fresh GPS available in ${inquiry.parsedArea.displayName}.")
            )

            val timeoutMins = settings.offerTimeoutMinutes.coerceIn(1, 60)
            val expiresAt = System.currentTimeMillis() + timeoutMins * 60_000L
            docRef.update(
                mapOf(
                    "status" to InquiryStatus.PENDING_ACCEPTANCE.name,
                    "offeredEmployeeId" to candidate.employee.id,
                    "offeredEmployeeUid" to candidate.employee.userId,
                    "assignedEmployeeId" to "",
                    "assignedEmployeeUid" to "",
                    "assignedEmployeeName" to "",
                    "distanceKm" to candidate.distanceKm,
                    "offerExpiresAtMillis" to expiresAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendHistory(
                inquiryId = inquiry.id,
                studentName = inquiry.studentName,
                postcode = inquiry.postcode,
                employeeId = candidate.employee.id,
                employeeName = candidate.employee.fullName,
                employeeUid = candidate.employee.userId,
                action = AllocationAction.OFFERED,
                distanceKm = candidate.distanceKm,
                details = "Auto-allocated to nearest instructor (${AllocationEngine.formatDistance(candidate.distanceKm)})",
                actorUid = adminUid
            )
            Result.success(
                AllocationOutcome(
                    inquiryId = inquiry.id,
                    status = InquiryStatus.PENDING_ACCEPTANCE,
                    offeredCandidate = candidate,
                    message = "Offered to ${candidate.employee.fullName} (${AllocationEngine.formatDistance(candidate.distanceKm)})",
                    inquirySnapshot = inquiry.copy(
                        status = InquiryStatus.PENDING_ACCEPTANCE.name,
                        offeredEmployeeId = candidate.employee.id,
                        offeredEmployeeUid = candidate.employee.userId,
                        distanceKm = candidate.distanceKm,
                        offerExpiresAtMillis = expiresAt,
                        allocationTimeoutMinutes = timeoutMins
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun manualReassign(
        inquiry: Inquiry,
        targetEmployee: Employee,
        locations: List<LiveLocation>,
        settings: DispatchSettings
    ): Result<AllocationOutcome> {
        val docRef = db.collection("inquiries").document(inquiry.id)
        return try {
            val adminUid = baseRepo.requireUserId()
            val empLoc = locations.firstOrNull { it.employeeId == targetEmployee.id }
            val dist = if (empLoc != null) {
                AllocationEngine.haversineKm(inquiry.latitude, inquiry.longitude, empLoc.latitude, empLoc.longitude)
            } else 0.0
            val timeoutMins = settings.offerTimeoutMinutes.coerceIn(1, 60)
            val expiresAt = System.currentTimeMillis() + timeoutMins * 60_000L

            docRef.update(
                mapOf(
                    "status" to InquiryStatus.PENDING_ACCEPTANCE.name,
                    "offeredEmployeeId" to targetEmployee.id,
                    "offeredEmployeeUid" to targetEmployee.userId,
                    "assignedEmployeeId" to "",
                    "assignedEmployeeUid" to "",
                    "assignedEmployeeName" to "",
                    "distanceKm" to dist,
                    "offerExpiresAtMillis" to expiresAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendHistory(
                inquiryId = inquiry.id,
                studentName = inquiry.studentName,
                postcode = inquiry.postcode,
                employeeId = targetEmployee.id,
                employeeName = targetEmployee.fullName,
                employeeUid = targetEmployee.userId,
                action = AllocationAction.REASSIGNED,
                distanceKm = dist,
                details = "Manually reassigned by Admin to ${targetEmployee.fullName}",
                actorUid = adminUid
            )
            if (targetEmployee.userId.isNotBlank()) {
                baseRepo.sendNotification(
                    recipientUid = targetEmployee.userId,
                    recipientEmployeeId = targetEmployee.id,
                    inquiryId = inquiry.id,
                    title = "Assigned Offer · ${inquiry.postcode}",
                    body = "Admin assigned ${inquiry.studentName} to you for acceptance.",
                    type = NotificationType.REASSIGNED
                )
            }
            Result.success(
                AllocationOutcome(
                    inquiryId = inquiry.id,
                    status = InquiryStatus.PENDING_ACCEPTANCE,
                    offeredCandidate = empLoc?.let { AllocationCandidate(targetEmployee, it, dist) },
                    message = "Reassigned to ${targetEmployee.fullName}",
                    inquirySnapshot = inquiry.copy(
                        status = InquiryStatus.PENDING_ACCEPTANCE.name,
                        offeredEmployeeId = targetEmployee.id,
                        offeredEmployeeUid = targetEmployee.userId,
                        distanceKm = dist,
                        offerExpiresAtMillis = expiresAt,
                        allocationTimeoutMinutes = timeoutMins
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markCompleted(inquiry: Inquiry, employee: Employee): Result<Unit> {
        val docRef = db.collection("inquiries").document(inquiry.id)
        return try {
            val actorUid = baseRepo.requireUserId()
            docRef.update(
                mapOf(
                    "status" to InquiryStatus.COMPLETED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendHistory(
                inquiryId = inquiry.id,
                studentName = inquiry.studentName,
                postcode = inquiry.postcode,
                employeeId = employee.id,
                employeeName = employee.fullName,
                employeeUid = actorUid,
                action = AllocationAction.COMPLETED,
                distanceKm = inquiry.distanceKm,
                details = "Marked completed by ${employee.fullName}",
                actorUid = actorUid
            )
            if (inquiry.createdByUid.isNotBlank()) {
                baseRepo.sendNotification(
                    recipientUid = inquiry.createdByUid,
                    recipientEmployeeId = "admin",
                    inquiryId = inquiry.id,
                    title = "Completed · ${inquiry.postcode}",
                    body = "${employee.fullName} completed ${inquiry.studentName}'s inquiry.",
                    type = NotificationType.INQUIRY_COMPLETED
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun appendHistory(
        inquiryId: String,
        studentName: String,
        postcode: String,
        employeeId: String,
        employeeName: String,
        employeeUid: String,
        action: AllocationAction,
        distanceKm: Double,
        details: String,
        actorUid: String
    ) {
        try {
            db.collection("allocationHistory").document().set(
                mapOf(
                    "inquiryId" to inquiryId,
                    "studentName" to studentName.take(120),
                    "postcode" to postcode.take(16),
                    "employeeId" to employeeId.take(128),
                    "employeeName" to employeeName.take(120),
                    "employeeUid" to employeeUid.take(128),
                    "action" to action.name,
                    "distanceKm" to distanceKm.coerceIn(0.0, 1000.0),
                    "details" to details.take(300),
                    "actorUid" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "allocationHistory")
        }
    }
}
