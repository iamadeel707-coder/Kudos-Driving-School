package com.example.data.repository

import com.example.data.model.AllocationAction
import com.example.data.model.DutyStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.ServiceArea
import com.example.data.model.TransmissionType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Populates strictly dummy test employees (10 across Birmingham & South West London)
 * and dummy student inquiries so the admin can immediately test map filters,
 * nearest-employee allocation, rejection cascades, and duplicate booking prevention.
 */
object DemoDataSeeder {

    data class SeedEmployee(
        val id: String,
        val fullName: String,
        val email: String,
        val phone: String,
        val area: ServiceArea,
        val transmission: TransmissionType,
        val vehicleReg: String,
        val dutyStatus: DutyStatus,
        val lat: Double,
        val lng: Double
    )

    data class SeedInquiry(
        val id: String,
        val studentName: String,
        val phone: String,
        val address: String,
        val postcode: String,
        val area: ServiceArea,
        val adminDistrict: String,
        val notes: String,
        val lat: Double,
        val lng: Double,
        val status: InquiryStatus,
        val urgent: Boolean,
        val assignedEmpId: String = "",
        val assignedEmpName: String = "",
        val offeredEmpId: String = "",
        val distanceKm: Double = 0.0
    )

    val demoEmployees = listOf(
        // Birmingham (5 instructors)
        SeedEmployee("emp_bhm_01", "Tariq Mahmood", "tariq.demo@drivedispatch.uk", "07700 900101", ServiceArea.BIRMINGHAM, TransmissionType.MANUAL, "BH21 XKD", DutyStatus.ONLINE, 52.4796, -1.9026),
        SeedEmployee("emp_bhm_02", "Sarah Jenkins", "sarah.demo@drivedispatch.uk", "07700 900102", ServiceArea.BIRMINGHAM, TransmissionType.AUTOMATIC, "BH22 LMN", DutyStatus.ONLINE, 52.4682, -1.9301),
        SeedEmployee("emp_bhm_03", "Harpreet Singh", "harpreet.demo@drivedispatch.uk", "07700 900103", ServiceArea.BIRMINGHAM, TransmissionType.BOTH, "BH23 TYR", DutyStatus.ONLINE, 52.4950, -1.8552),
        SeedEmployee("emp_bhm_04", "Daniel Brooks", "daniel.demo@drivedispatch.uk", "07700 900104", ServiceArea.BIRMINGHAM, TransmissionType.MANUAL, "BH24 VKP", DutyStatus.OFFLINE, 52.4410, -1.9150),
        SeedEmployee("emp_bhm_05", "Nadia Hussain", "nadia.demo@drivedispatch.uk", "07700 900105", ServiceArea.BIRMINGHAM, TransmissionType.AUTOMATIC, "BH25 QWE", DutyStatus.ONLINE, 52.5120, -1.8980),
        // South West London (5 instructors)
        SeedEmployee("emp_swl_01", "Oliver Grant", "oliver.demo@drivedispatch.uk", "07700 900201", ServiceArea.SOUTH_WEST_LONDON, TransmissionType.MANUAL, "SW21 ABC", DutyStatus.ONLINE, 51.4613, -0.2141),
        SeedEmployee("emp_swl_02", "Priya Patel", "priya.demo@drivedispatch.uk", "07700 900202", ServiceArea.SOUTH_WEST_LONDON, TransmissionType.AUTOMATIC, "SW22 DEF", DutyStatus.ONLINE, 51.4480, -0.1725),
        SeedEmployee("emp_swl_03", "James O'Connor", "james.demo@drivedispatch.uk", "07700 900203", ServiceArea.SOUTH_WEST_LONDON, TransmissionType.BOTH, "SW23 GHJ", DutyStatus.ONLINE, 51.4215, -0.2064),
        SeedEmployee("emp_swl_04", "Amira Begum", "amira.demo@drivedispatch.uk", "07700 900204", ServiceArea.SOUTH_WEST_LONDON, TransmissionType.AUTOMATIC, "SW24 KLM", DutyStatus.OFFLINE, 51.4730, -0.1550),
        SeedEmployee("emp_swl_05", "Callum Wright", "callum.demo@drivedispatch.uk", "07700 900205", ServiceArea.SOUTH_WEST_LONDON, TransmissionType.MANUAL, "SW25 NOP", DutyStatus.ONLINE, 51.4342, -0.2440)
    )

    val demoInquiries = listOf(
        SeedInquiry(
            id = "inq_demo_01",
            studentName = "Maya Sharma (Demo)",
            phone = "07700 901001",
            address = "14 Hagley Road, Edgbaston",
            postcode = "B16 8AU",
            area = ServiceArea.BIRMINGHAM,
            adminDistrict = "Birmingham",
            notes = "Evening automatic lessons preferred",
            lat = 52.4738,
            lng = -1.9265,
            status = InquiryStatus.PENDING_ACCEPTANCE,
            urgent = false,
            offeredEmpId = "emp_bhm_02",
            distanceKm = 0.7
        ),
        SeedInquiry(
            id = "inq_demo_02",
            studentName = "Liam Carter (Demo)",
            phone = "07700 901002",
            address = "88 Coventry Road, Small Heath",
            postcode = "B10 0AX",
            area = ServiceArea.BIRMINGHAM,
            adminDistrict = "Birmingham",
            notes = "Beginner manual course, flexible weekends",
            lat = 52.4704,
            lng = -1.8565,
            status = InquiryStatus.ASSIGNED,
            urgent = false,
            assignedEmpId = "emp_bhm_03",
            assignedEmpName = "Harpreet Singh",
            distanceKm = 2.7
        ),
        SeedInquiry(
            id = "inq_demo_03",
            studentName = "Chloe Bennett (Demo)",
            phone = "07700 901003",
            address = "29 High Street, Putney",
            postcode = "SW15 1SN",
            area = ServiceArea.SOUTH_WEST_LONDON,
            adminDistrict = "Wandsworth",
            notes = "Test booked next month, needs 10hr refresher",
            lat = 51.4638,
            lng = -0.2156,
            status = InquiryStatus.AVAILABLE,
            urgent = true
        ),
        SeedInquiry(
            id = "inq_demo_04",
            studentName = "Noah Evans (Demo)",
            phone = "07700 901004",
            address = "51 The Broadway, Wimbledon",
            postcode = "SW19 1QB",
            area = ServiceArea.SOUTH_WEST_LONDON,
            adminDistrict = "Merton",
            notes = "No nearby instructor accepted earlier slot",
            lat = 51.4210,
            lng = -0.2060,
            status = InquiryStatus.UNALLOCATED,
            urgent = true
        ),
        SeedInquiry(
            id = "inq_demo_05",
            studentName = "Zara Malik (Demo)",
            phone = "07700 901005",
            address = "72 Balham High Road",
            postcode = "SW12 9AG",
            area = ServiceArea.SOUTH_WEST_LONDON,
            adminDistrict = "Wandsworth",
            notes = "Completed 2hr assessment lesson",
            lat = 51.4435,
            lng = -0.1525,
            status = InquiryStatus.COMPLETED,
            urgent = false,
            assignedEmpId = "emp_swl_02",
            assignedEmpName = "Priya Patel",
            distanceKm = 1.5
        )
    )

    suspend fun seedAll(db: FirebaseFirestore, adminUid: String): Result<Unit> = runCatching {
        val batch = db.batch()
        val now = FieldValue.serverTimestamp()

        val settingsRef = db.collection("settings").document("dispatch")
        batch.set(
            settingsRef,
            mapOf(
                "offerTimeoutMinutes" to 5L,
                "locationFreshnessMinutes" to 10L,
                "autoReassignEnabled" to true,
                "maxAllocationRadiusKm" to 35.0,
                "updatedAt" to now
            )
        )

        for (emp in demoEmployees) {
            val empRef = db.collection("employees").document(emp.id)
            batch.set(
                empRef,
                mapOf(
                    "userId" to "",
                    "fullName" to emp.fullName,
                    "email" to emp.email,
                    "phone" to emp.phone,
                    "area" to emp.area.name,
                    "transmissionType" to emp.transmission.name,
                    "vehicleReg" to emp.vehicleReg,
                    "active" to true,
                    "dutyStatus" to emp.dutyStatus.name,
                    "acceptingInquiries" to true,
                    "consentGranted" to true,
                    "shiftStartHour" to 8L,
                    "shiftEndHour" to 20L,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )

            val locRef = db.collection("liveLocations").document(emp.id)
            batch.set(
                locRef,
                mapOf(
                    "employeeId" to emp.id,
                    "ownerUid" to "",
                    "fullName" to emp.fullName,
                    "area" to emp.area.name,
                    "dutyStatus" to emp.dutyStatus.name,
                    "latitude" to emp.lat,
                    "longitude" to emp.lng,
                    "accuracyMeters" to 12.0,
                    "source" to "ADMIN_TEST",
                    "updatedAt" to now
                )
            )
        }

        val expiresAt = System.currentTimeMillis() + 5 * 60_000L
        for (inq in demoInquiries) {
            val inqRef = db.collection("inquiries").document(inq.id)
            batch.set(
                inqRef,
                mapOf(
                    "studentName" to inq.studentName,
                    "phone" to inq.phone,
                    "address" to inq.address,
                    "postcode" to inq.postcode,
                    "area" to inq.area.name,
                    "adminDistrict" to inq.adminDistrict,
                    "notes" to inq.notes,
                    "latitude" to inq.lat,
                    "longitude" to inq.lng,
                    "status" to inq.status.name,
                    "urgent" to inq.urgent,
                    "offeredEmployeeId" to inq.offeredEmpId,
                    "offeredEmployeeUid" to "",
                    "assignedEmployeeId" to inq.assignedEmpId,
                    "assignedEmployeeUid" to "",
                    "assignedEmployeeName" to inq.assignedEmpName,
                    "distanceKm" to inq.distanceKm,
                    "rejectedEmployeeIds" to emptyList<String>(),
                    "offerExpiresAtMillis" to if (inq.status == InquiryStatus.PENDING_ACCEPTANCE) expiresAt else 0L,
                    "allocationTimeoutMinutes" to 5L,
                    "createdByUid" to adminUid,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )

            val histRef = db.collection("allocationHistory").document("hist_${inq.id}")
            batch.set(
                histRef,
                mapOf(
                    "inquiryId" to inq.id,
                    "studentName" to inq.studentName,
                    "postcode" to inq.postcode,
                    "employeeId" to (inq.assignedEmpId.ifBlank { inq.offeredEmpId }),
                    "employeeName" to inq.assignedEmpName,
                    "employeeUid" to "",
                    "action" to when (inq.status) {
                        InquiryStatus.PENDING_ACCEPTANCE -> AllocationAction.OFFERED.name
                        InquiryStatus.ASSIGNED -> AllocationAction.ACCEPTED.name
                        InquiryStatus.COMPLETED -> AllocationAction.COMPLETED.name
                        InquiryStatus.UNALLOCATED -> AllocationAction.UNALLOCATED.name
                        else -> AllocationAction.CREATED.name
                    },
                    "distanceKm" to inq.distanceKm,
                    "details" to "Initial demo seed record (${inq.status.displayName})",
                    "actorUid" to adminUid,
                    "createdAt" to now
                )
            )
        }

        batch.commit().await()
    }
}
