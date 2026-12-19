package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AllocationEngine
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryStatus
import com.example.data.model.LiveLocation
import com.example.data.model.ServiceArea
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

sealed interface MapSelection {
    data class EmployeePin(val employee: Employee, val location: LiveLocation?, val fresh: Boolean) : MapSelection
    data class InquiryPin(val inquiry: Inquiry) : MapSelection
}

/**
 * Interactive free OpenStreetMap view powered by osmdroid (zero API keys, zero billing).
 * Marker colors follow spec strictly:
 * - Green (#15803D): Available online instructor with fresh GPS
 * - Grey (#64748B): Offline or stale GPS instructor
 * - Blue (#2563EB): New/Available student inquiry
 * - Orange (#D97706): Assigned / Pending Acceptance inquiry
 * - Red (#DC2626): Urgent or Unallocated inquiry
 */
@Composable
fun DispatchOsmMap(
    selectedArea: ServiceArea?,
    employees: List<Employee>,
    locations: List<LiveLocation>,
    inquiries: List<Inquiry>,
    freshnessMinutes: Long,
    onMarkerSelected: (MapSelection) -> Unit,
    modifier: Modifier = Modifier,
    focusPoint: GeoPoint? = null,
    focusZoom: Double = 13.5
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom((selectedArea ?: ServiceArea.BIRMINGHAM).defaultZoom)
            controller.setCenter(
                focusPoint ?: GeoPoint(
                    (selectedArea ?: ServiceArea.BIRMINGHAM).centerLat,
                    (selectedArea ?: ServiceArea.BIRMINGHAM).centerLng
                )
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { mv ->
            val targetCenter = focusPoint ?: when (selectedArea) {
                ServiceArea.BIRMINGHAM -> GeoPoint(ServiceArea.BIRMINGHAM.centerLat, ServiceArea.BIRMINGHAM.centerLng)
                ServiceArea.SOUTH_WEST_LONDON -> GeoPoint(ServiceArea.SOUTH_WEST_LONDON.centerLat, ServiceArea.SOUTH_WEST_LONDON.centerLng)
                null -> GeoPoint(51.97, -1.04) // Midpoint covering Birmingham & SW London
            }
            val targetZoom = when {
                focusPoint != null -> focusZoom
                selectedArea != null -> selectedArea.defaultZoom
                else -> 7.4
            }
            val currentTag = mv.tag as? String
            val nextTag = "${selectedArea?.name ?: "ALL"}_${focusPoint?.latitude}_${focusPoint?.longitude}"
            if (currentTag != nextTag) {
                mv.tag = nextTag
                mv.controller.setZoom(targetZoom)
                mv.controller.animateTo(targetCenter)
            }

            mv.overlays.clear()
            val now = System.currentTimeMillis()
            val locByEmp = locations.associateBy { it.employeeId }

            // Employee markers
            employees
                .filter { selectedArea == null || it.parsedArea == selectedArea }
                .forEach { emp ->
                    val loc = locByEmp[emp.id] ?: return@forEach
                    val fresh = AllocationEngine.isLocationFresh(loc, now, freshnessMinutes)
                    val isLiveAvailable = emp.active && emp.parsedDutyStatus == DutyStatus.ONLINE && fresh
                    val colorHex = if (isLiveAvailable) 0xFF15803D.toInt() else 0xFF64748B.toInt()
                    val marker = Marker(mv).apply {
                        position = GeoPoint(loc.latitude, loc.longitude)
                        title = "${emp.fullName} (${if (isLiveAvailable) "Available" else if (emp.parsedDutyStatus == DutyStatus.ONLINE) "Stale GPS" else "Offline"})"
                        icon = createPinDrawable(context, colorHex, isEmployee = true)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        setOnMarkerClickListener { _, _ ->
                            onMarkerSelected(MapSelection.EmployeePin(emp, loc, fresh))
                            true
                        }
                    }
                    mv.overlays.add(marker)
                }

            // Inquiry markers
            inquiries
                .filter { selectedArea == null || it.parsedArea == selectedArea }
                .filter { it.parsedStatus != InquiryStatus.COMPLETED }
                .forEach { inq ->
                    val colorHex = when {
                        inq.parsedStatus == InquiryStatus.UNALLOCATED || inq.urgent -> 0xFFDC2626.toInt()
                        inq.parsedStatus == InquiryStatus.ASSIGNED || inq.parsedStatus == InquiryStatus.PENDING_ACCEPTANCE -> 0xFFC2410C.toInt()
                        else -> 0xFF2563EB.toInt()
                    }
                    val marker = Marker(mv).apply {
                        position = GeoPoint(inq.latitude, inq.longitude)
                        title = "${inq.studentName} · ${inq.postcode}"
                        icon = createPinDrawable(context, colorHex, isEmployee = false)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        setOnMarkerClickListener { _, _ ->
                            onMarkerSelected(MapSelection.InquiryPin(inq))
                            true
                        }
                    }
                    mv.overlays.add(marker)
                }

            mv.invalidate()
        }
    )
}

private fun createPinDrawable(context: Context, color: Int, isEmployee: Boolean): BitmapDrawable {
    val size = 64
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val cx = size / 2f

    if (isEmployee) {
        // Outer white ring + colored dot representing live instructor vehicle
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(cx, cx, 24f, paint)
        paint.color = color
        canvas.drawCircle(cx, cx, 19f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(cx, cx, 6f, paint)
    } else {
        // Classic teardrop pin for student inquiry
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(cx, 24f, 20f, paint)
        paint.color = color
        canvas.drawCircle(cx, 24f, 16f, paint)
        val path = android.graphics.Path().apply {
            moveTo(cx - 12f, 32f)
            lineTo(cx, 58f)
            lineTo(cx + 12f, 32f)
            close()
        }
        canvas.drawPath(path, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(cx, 24f, 6f, paint)
    }

    return BitmapDrawable(context.resources, bitmap)
}
