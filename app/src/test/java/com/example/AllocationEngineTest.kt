package com.example

import com.example.data.AllocationEngine
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.LiveLocation
import com.example.data.model.ServiceArea
import com.example.data.remote.PostcodesRepository
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AllocationEngineTest {

    private val nowMillis = 1_760_000_000_000L

    private fun freshTimestamp(ageMinutes: Long = 1L): Timestamp =
        Timestamp(Date(nowMillis - ageMinutes * 60_000L))

    private fun emp(
        id: String,
        name: String,
        area: ServiceArea = ServiceArea.BIRMINGHAM,
        online: Boolean = true,
        active: Boolean = true,
        consent: Boolean = true
    ) = Employee(
        id = id,
        fullName = name,
        area = area.name,
        dutyStatus = if (online) DutyStatus.ONLINE.name else DutyStatus.OFFLINE.name,
        active = active,
        acceptingInquiries = true,
        consentGranted = consent
    )

    private fun loc(
        empId: String,
        lat: Double,
        lng: Double,
        ageMinutes: Long = 1L,
        online: Boolean = true
    ) = LiveLocation(
        id = empId,
        employeeId = empId,
        latLngDummy = Unit,
        dutyStatus = if (online) DutyStatus.ONLINE.name else DutyStatus.OFFLINE.name,
        latitude = lat,
        longitude = lng,
        updatedAt = freshTimestamp(ageMinutes)
    )

    private fun LiveLocation(
        id: String,
        employeeId: String,
        @Suppress("UNUSED_PARAMETER") latLngDummy: Unit,
        dutyStatus: String,
        latitude: Double,
        longitude: Double,
        updatedAt: Timestamp
    ) = LiveLocation(
        id = id,
        employeeId = employeeId,
        ownerUid = "uid_$id",
        fullName = id,
        area = ServiceArea.BIRMINGHAM.name,
        dutyStatus = dutyStatus,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = 10.0,
        source = "GPS",
        updatedAt = updatedAt
    )

    @Test
    fun `haversine distance between Birmingham and SW London is accurate`() {
        val dist = AllocationEngine.haversineKm(52.4862, -1.8904, 51.4545, -0.1947)
        assertTrue("Expected ~162 km, got $dist", dist in 155.0..170.0)
    }

    @Test
    fun `stale GPS location is excluded and never treated as live`() {
        val stale = loc("emp_stale", 52.4738, -1.9265, ageMinutes = 25L)
        assertFalse(AllocationEngine.isLocationFresh(stale, nowMillis, maxAgeMinutes = 10L))

        val fresh = loc("emp_fresh", 52.4738, -1.9265, ageMinutes = 3L)
        assertTrue(AllocationEngine.isLocationFresh(fresh, nowMillis, maxAgeMinutes = 10L))
    }

    @Test
    fun `selects nearest eligible instructor and cascades on rejection`() {
        val inquiry = Inquiry(
            id = "inq_1",
            latitude = 52.4738,
            longitude = -1.9265,
            area = ServiceArea.BIRMINGHAM.name
        )
        val employees = listOf(
            emp("emp_closest_stale", "Stale Close"),
            emp("emp_offline", "Offline Close", online = false),
            emp("emp_no_consent", "No Consent", consent = false),
            emp("emp_near", "Near Live"),
            emp("emp_far", "Far Live"),
            emp("emp_london", "London", area = ServiceArea.SOUTH_WEST_LONDON)
        )
        val locations = listOf(
            loc("emp_closest_stale", 52.4739, -1.9265, ageMinutes = 30L),
            loc("emp_offline", 52.4738, -1.9266, ageMinutes = 1L, online = false),
            loc("emp_no_consent", 52.4738, -1.9264, ageMinutes = 1L),
            loc("emp_near", 52.4700, -1.9200, ageMinutes = 2L),
            loc("emp_far", 52.5100, -1.8900, ageMinutes = 2L),
            loc("emp_london", 51.4600, -0.2100, ageMinutes = 1L)
        )

        val first = AllocationEngine.selectNearestEligible(
            inquiry = inquiry,
            employees = employees,
            locations = locations,
            nowMillis = nowMillis,
            freshnessMinutes = 10L
        )
        assertNotNull(first)
        assertEquals("emp_near", first?.employee?.id)

        // After emp_near rejects, cascades automatically to emp_far
        val second = AllocationEngine.selectNearestEligible(
            inquiry = inquiry.copy(rejectedEmployeeIds = listOf("emp_near")),
            employees = employees,
            locations = locations,
            nowMillis = nowMillis,
            freshnessMinutes = 10L
        )
        assertNotNull(second)
        assertEquals("emp_far", second?.employee?.id)

        // After all eligible reject, returns null (sent to Unallocated)
        val none = AllocationEngine.selectNearestEligible(
            inquiry = inquiry.copy(rejectedEmployeeIds = listOf("emp_near", "emp_far")),
            employees = employees,
            locations = locations,
            nowMillis = nowMillis,
            freshnessMinutes = 10L
        )
        assertNull(none)
    }

    @Test
    fun `postcode regex and UK area inference work accurately`() {
        val repo = PostcodesRepository()
        assertTrue(repo.isRoughlyValidUkPostcodeFormat("B15 2TT"))
        assertTrue(repo.isRoughlyValidUkPostcodeFormat("sw152pu"))
        assertFalse(repo.isRoughlyValidUkPostcodeFormat("INVALID"))
        assertFalse(repo.isRoughlyValidUkPostcodeFormat("12345"))

        assertEquals(
            ServiceArea.BIRMINGHAM,
            PostcodesRepository.inferArea(52.48, -1.89, "Birmingham")
        )
        assertEquals(
            ServiceArea.SOUTH_WEST_LONDON,
            PostcodesRepository.inferArea(51.46, -0.21, "Wandsworth")
        )
    }
}
