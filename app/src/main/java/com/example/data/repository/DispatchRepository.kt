package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.AllocationHistory
import com.example.data.model.ChatMessage
import com.example.data.model.DispatchNotification
import com.example.data.model.DispatchSettings
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.LiveLocation
import com.example.data.model.NotificationType
import com.example.data.model.ResolvedSession
import com.example.data.model.ServiceArea
import com.example.data.model.TransmissionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

const val BOOTSTRAPPED_ADMIN_EMAIL = "iamadeel707@gmail.com"

class DispatchRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    /**
     * Resolves user role strictly against verified email, /admins allowlist, or pre-registered /employees record.
     * Never stores passwords in Firestore.
     */
    suspend fun resolveSession(user: FirebaseUser): Result<ResolvedSession> = try {
        val uid = user.uid
        val email = user.email?.trim()?.lowercase().orEmpty()
        val displayName = (user.displayName ?: email.substringBefore("@")).ifBlank { "User" }.take(100)

        val isBootstrappedAdmin = user.isEmailVerified && email == BOOTSTRAPPED_ADMIN_EMAIL
        val adminDocExists = try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }

        if (isBootstrappedAdmin || adminDocExists) {
            upsertUserProfile(uid, email, displayName, UserRole.ADMIN, "")
            Result.success(
                ResolvedSession(
                    uid = uid,
                    email = email,
                    displayName = displayName,
                    role = UserRole.ADMIN,
                    isActivated = true
                )
            )
        } else {
            // Check linked employee by UID first, then by verified email
            val byUid = db.collection("employees")
                .whereEqualTo("userId", uid)
                .get()
                .await()
                .toObjects(Employee::class.java, ServerTimestampBehavior.ESTIMATE)
                .firstOrNull()

            var emp = byUid
            if (emp == null && user.isEmailVerified && email.isNotBlank()) {
                emp = db.collection("employees")
                    .whereEqualTo("email", email)
                    .get()
                    .await()
                    .toObjects(Employee::class.java, ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull()

                // Link employee UID automatically on first verified login
                if (emp != null && emp.userId.isBlank()) {
                    db.collection("employees").document(emp.id).update(
                        mapOf(
                            "userId" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    emp = emp.copy(userId = uid)
                }
            }

            upsertUserProfile(uid, email, displayName, UserRole.EMPLOYEE, emp?.id.orEmpty())
            Result.success(
                ResolvedSession(
                    uid = uid,
                    email = email,
                    displayName = emp?.fullName ?: displayName,
                    role = UserRole.EMPLOYEE,
                    employeeRecord = emp,
                    isActivated = emp != null && emp.active
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/${user.uid}")
        Result.failure(e)
    }

    private suspend fun upsertUserProfile(
        uid: String,
        email: String,
        displayName: String,
        role: UserRole,
        employeeId: String
    ) {
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "email" to email.ifBlank { "unknown@example.com" },
                "displayName" to displayName.take(100),
                "role" to role.name,
                "employeeId" to employeeId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } else {
            val existing = snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
            if (existing != null && (existing.displayName != displayName || existing.employeeId != employeeId)) {
                docRef.update(
                    mapOf(
                        "displayName" to displayName.take(100),
                        "employeeId" to employeeId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    // --- Real-time Admin Observations ---
    fun observeAllEmployees(): Flow<List<Employee>> =
        db.collection("employees")
            .snapshots()
            .map { snap ->
                snap.toObjects(Employee::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName.lowercase() }
            }

    fun observeAllLiveLocations(): Flow<List<LiveLocation>> =
        db.collection("liveLocations")
            .snapshots()
            .map { snap ->
                snap.toObjects(LiveLocation::class.java, ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAllInquiries(): Flow<List<Inquiry>> =
        db.collection("inquiries")
            .snapshots()
            .map { snap ->
                snap.toObjects(Inquiry::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeAllHistory(): Flow<List<AllocationHistory>> =
        db.collection("allocationHistory")
            .snapshots()
            .map { snap ->
                snap.toObjects(AllocationHistory::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeSettings(): Flow<DispatchSettings> =
        db.collection("settings").document("dispatch")
            .snapshots()
            .map { snap ->
                snap.toObject(DispatchSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: DispatchSettings()
            }

    // --- Real-time Scoped Employee Observations (Strictly aligned with firestore.rules) ---
    fun observeEmployeeByUid(uid: String): Flow<Employee?> =
        db.collection("employees")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Employee::class.java, ServerTimestampBehavior.ESTIMATE).firstOrNull()
            }

    fun observeOwnLocation(uid: String): Flow<LiveLocation?> =
        db.collection("liveLocations")
            .whereEqualTo("ownerUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(LiveLocation::class.java, ServerTimestampBehavior.ESTIMATE).firstOrNull()
            }

    fun observeEmployeeInquiries(uid: String): Flow<List<Inquiry>> {
        val offered = db.collection("inquiries")
            .whereEqualTo("offeredEmployeeUid", uid)
            .snapshots()
            .map { it.toObjects(Inquiry::class.java, ServerTimestampBehavior.ESTIMATE) }
        val assigned = db.collection("inquiries")
            .whereEqualTo("assignedEmployeeUid", uid)
            .snapshots()
            .map { it.toObjects(Inquiry::class.java, ServerTimestampBehavior.ESTIMATE) }
        return combine(offered, assigned) { listA, listB ->
            (listA + listB).distinctBy { it.id }
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeNotificationsForUser(uid: String): Flow<List<DispatchNotification>> =
        db.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DispatchNotification::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    // --- Employee Management (Admin) ---
    suspend fun addEmployee(
        fullName: String,
        email: String,
        phone: String,
        area: ServiceArea,
        transmissionType: TransmissionType,
        vehicleReg: String,
        shiftStartHour: Long,
        shiftEndHour: Long
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.trim()
        val ref = db.collection("employees").document()
        return try {
            requireUserId()
            require(cleanName.length >= 2) { "Enter instructor full name." }
            require(cleanEmail.contains("@")) { "Enter a valid Google account email." }
            require(cleanPhone.length >= 5) { "Enter a valid phone number." }

            val payload = mapOf(
                "userId" to "",
                "fullName" to cleanName.take(100),
                "email" to cleanEmail.take(160),
                "phone" to cleanPhone.take(30),
                "area" to area.name,
                "transmissionType" to transmissionType.name,
                "vehicleReg" to vehicleReg.trim().uppercase().take(24),
                "active" to true,
                "dutyStatus" to DutyStatus.OFFLINE.name,
                "acceptingInquiries" to true,
                "consentGranted" to false,
                "shiftStartHour" to shiftStartHour.coerceIn(0, 23),
                "shiftEndHour" to shiftEndHour.coerceIn(0, 24),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployee(
        employeeId: String,
        fullName: String,
        email: String,
        phone: String,
        area: ServiceArea,
        transmissionType: TransmissionType,
        vehicleReg: String,
        active: Boolean,
        shiftStartHour: Long,
        shiftEndHour: Long
    ): Result<Unit> {
        val path = "employees/$employeeId"
        return try {
            requireUserId()
            require(employeeId.isNotBlank())
            db.collection("employees").document(employeeId).update(
                mapOf(
                    "fullName" to fullName.trim().take(100),
                    "email" to email.trim().lowercase().take(160),
                    "phone" to phone.trim().take(30),
                    "area" to area.name,
                    "transmissionType" to transmissionType.name,
                    "vehicleReg" to vehicleReg.trim().uppercase().take(24),
                    "active" to active,
                    "shiftStartHour" to shiftStartHour.coerceIn(0, 23),
                    "shiftEndHour" to shiftEndHour.coerceIn(0, 24),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleEmployeeActive(employeeId: String, active: Boolean): Result<Unit> = try {
        requireUserId()
        val updates = mutableMapOf<String, Any>(
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!active) {
            updates["dutyStatus"] = DutyStatus.OFFLINE.name
        }
        db.collection("employees").document(employeeId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "employees/$employeeId")
        Result.failure(e)
    }

    suspend fun deleteEmployee(employeeId: String): Result<Unit> = try {
        requireUserId()
        require(employeeId.isNotBlank())
        db.collection("employees").document(employeeId).delete().await()
        try {
            db.collection("liveLocations").document(employeeId).delete().await()
        } catch (_: Exception) {
            // Live location document may not exist yet for newly created instructors.
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "employees/$employeeId")
        Result.failure(e)
    }

    suspend fun deleteInquiry(inquiryId: String): Result<Unit> = try {
        requireUserId()
        require(inquiryId.isNotBlank())
        db.collection("inquiries").document(inquiryId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "inquiries/$inquiryId")
        Result.failure(e)
    }

    suspend fun updateEmployeeDutyStatus(
        employee: Employee,
        dutyStatus: DutyStatus,
        consentGranted: Boolean,
        isAdminActing: Boolean = false
    ): Result<Unit> {
        val path = "employees/${employee.id}"
        return try {
            val uid = requireUserId()
            val updateMap = mutableMapOf<String, Any>(
                "dutyStatus" to dutyStatus.name,
                "consentGranted" to consentGranted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isAdminActing) {
                updateMap["userId"] = uid
            }
            db.collection("employees").document(employee.id).update(updateMap).await()

            // Mirror offline status on liveLocations if document already exists
            val locRef = db.collection("liveLocations").document(employee.id)
            if (dutyStatus == DutyStatus.OFFLINE) {
                val locSnap = locRef.get().await()
                if (locSnap.exists()) {
                    locRef.update(
                        mapOf(
                            "dutyStatus" to DutyStatus.OFFLINE.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLiveLocation(
        employeeId: String,
        ownerUid: String,
        fullName: String,
        area: ServiceArea,
        dutyStatus: DutyStatus,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        source: String = "GPS"
    ): Result<Unit> {
        val path = "liveLocations/$employeeId"
        return try {
            requireUserId()
            val payload = mapOf(
                "employeeId" to employeeId,
                "ownerUid" to ownerUid,
                "fullName" to fullName.take(100),
                "area" to area.name,
                "dutyStatus" to dutyStatus.name,
                "latitude" to latitude,
                "longitude" to longitude,
                "accuracyMeters" to accuracyMeters.coerceIn(0.0, 50_000.0),
                "source" to if (source == "ADMIN_TEST") "ADMIN_TEST" else "GPS",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("liveLocations").document(employeeId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        offerTimeoutMinutes: Long,
        locationFreshnessMinutes: Long,
        autoReassignEnabled: Boolean,
        maxAllocationRadiusKm: Double
    ): Result<Unit> = try {
        requireUserId()
        db.collection("settings").document("dispatch").set(
            mapOf(
                "offerTimeoutMinutes" to offerTimeoutMinutes.coerceIn(1, 60),
                "locationFreshnessMinutes" to locationFreshnessMinutes.coerceIn(1, 60),
                "autoReassignEnabled" to autoReassignEnabled,
                "maxAllocationRadiusKm" to maxAllocationRadiusKm.coerceIn(1.0, 200.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "settings/dispatch")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("notifications").document(notificationId).update("read", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun sendNotification(
        recipientUid: String,
        recipientEmployeeId: String,
        inquiryId: String,
        title: String,
        body: String,
        type: NotificationType
    ): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("notifications").document()
        ref.set(
            mapOf(
                "recipientUid" to recipientUid,
                "recipientEmployeeId" to recipientEmployeeId,
                "inquiryId" to inquiryId,
                "title" to title.take(120),
                "body" to body.take(400),
                "type" to type.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    // --- Real-time Team Live Chat ---
    fun observeTeamChatMessages(): Flow<List<ChatMessage>> =
        db.collection("chatMessages")
            .whereEqualTo("roomId", "team")
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    suspend fun sendChatMessage(
        senderName: String,
        senderRole: UserRole,
        text: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "Message cannot be empty." }
        val ref = db.collection("chatMessages").document()
        ref.set(
            mapOf(
                "roomId" to "team",
                "senderUid" to uid,
                "senderName" to senderName.trim().ifBlank { "Kudos Member" }.take(100),
                "senderRole" to senderRole.name,
                "text" to trimmed.take(600),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "chatMessages")
        Result.failure(e)
    }

    suspend fun deleteChatMessage(messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("chatMessages").document(messageId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "chatMessages/$messageId")
        Result.failure(e)
    }

    suspend fun seedDemoData(): Result<Unit> = try {
        val uid = requireUserId()
        DemoDataSeeder.seedAll(db, uid)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "seedDemoData")
        Result.failure(e)
    }
}
