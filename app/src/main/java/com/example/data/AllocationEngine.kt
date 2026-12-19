package com.example.data

import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.LiveLocation
import com.example.data.model.ServiceArea
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class AllocationCandidate(
    val employee: Employee,
    val location: LiveLocation,
    val distanceKm: Double
)

object AllocationEngine {
    private const val EARTH_RADIUS_KM = 6371.0

    /**
     * Computes great-circle Haversine distance in kilometers between two GPS coordinates.
     */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    /**
     * Never treat an old GPS location as live.
     * Freshness is strictly enforced against the configurable freshness window.
     */
    fun isLocationFresh(
        location: LiveLocation?,
        nowMillis: Long,
        maxAgeMinutes: Long
    ): Boolean {
        if (location == null) return false
        val updatedMillis = location.updatedAt?.toDate()?.time ?: return false
        val maxAgeMillis = maxAgeMinutes.coerceAtLeast(1L) * 60_000L
        val ageMillis = nowMillis - updatedMillis
        return ageMillis in -60_000L..maxAgeMillis
    }

    fun locationAgeMinutes(location: LiveLocation?, nowMillis: Long): Long? {
        val updatedMillis = location?.updatedAt?.toDate()?.time ?: return null
        return ((nowMillis - updatedMillis).coerceAtLeast(0L)) / 60_000L
    }

    fun isWithinShiftHours(employee: Employee, currentHour24: Int): Boolean {
        val start = employee.shiftStartHour.toInt()
        val end = employee.shiftEndHour.toInt()
        return if (start <= end) {
            currentHour24 in start..end
        } else {
            currentHour24 >= start || currentHour24 <= end
        }
    }

    /**
     * Returns all eligible instructors sorted strictly by nearest distance to the student.
     */
    fun rankEligibleCandidates(
        inquiryLat: Double,
        inquiryLng: Double,
        inquiryArea: ServiceArea,
        employees: List<Employee>,
        locationsByEmployeeId: Map<String, LiveLocation>,
        excludedEmployeeIds: Set<String>,
        nowMillis: Long,
        freshnessMinutes: Long,
        maxRadiusKm: Double,
        requireSameArea: Boolean = true
    ): List<AllocationCandidate> {
        return employees
            .asSequence()
            .filter { it.active }
            .filter { it.acceptingInquiries }
            .filter { it.consentGranted }
            .filter { it.parsedDutyStatus == DutyStatus.ONLINE }
            .filter { it.id !in excludedEmployeeIds }
            .filter { !requireSameArea || it.parsedArea == inquiryArea }
            .mapNotNull { emp ->
                val loc = locationsByEmployeeId[emp.id] ?: return@mapNotNull null
                if (loc.parsedDutyStatus != DutyStatus.ONLINE) return@mapNotNull null
                if (!isLocationFresh(loc, nowMillis, freshnessMinutes)) return@mapNotNull null
                val dist = haversineKm(inquiryLat, inquiryLng, loc.latitude, loc.longitude)
                if (dist > maxRadiusKm) return@mapNotNull null
                AllocationCandidate(employee = emp, location = loc, distanceKm = dist)
            }
            .sortedBy { it.distanceKm }
            .toList()
    }

    fun selectNearestEligible(
        inquiry: Inquiry,
        employees: List<Employee>,
        locations: List<LiveLocation>,
        additionalExcludedIds: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis(),
        freshnessMinutes: Long = 10L,
        maxRadiusKm: Double = 35.0
    ): AllocationCandidate? {
        val locMap = locations.associateBy { it.employeeId }
        val excluded = inquiry.rejectedEmployeeIds.toSet() + additionalExcludedIds
        return rankEligibleCandidates(
            inquiryLat = inquiry.latitude,
            inquiryLng = inquiry.longitude,
            inquiryArea = inquiry.parsedArea,
            employees = employees,
            locationsByEmployeeId = locMap,
            excludedEmployeeIds = excluded,
            nowMillis = nowMillis,
            freshnessMinutes = freshnessMinutes,
            maxRadiusKm = maxRadiusKm,
            requireSameArea = true
        ).firstOrNull()
    }

    fun formatDistance(distanceKm: Double): String {
        val miles = distanceKm * 0.621371
        return String.format(java.util.Locale.UK, "%.1f mi (%.1f km)", miles, distanceKm)
    }
}
