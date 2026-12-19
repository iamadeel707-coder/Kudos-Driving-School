package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.DutyStatus
import com.example.data.model.ServiceArea
import com.example.data.repository.DispatchRepository
import com.example.util.NotificationHelper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TrackingTelemetry(
    val running: Boolean = false,
    val employeeId: String = "",
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastAccuracyMeters: Double? = null,
    val lastUpdatedMillis: Long? = null,
    val statusMessage: String = "Offline"
)

class LocationTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var repository: DispatchRepository

    private var activeEmployeeId: String = ""
    private var activeEmployeeName: String = "Instructor"
    private var activeOwnerUid: String = ""
    private var activeArea: ServiceArea = ServiceArea.BIRMINGHAM
    private var locationCallback: LocationCallback? = null

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        repository = DispatchRepository(db)
        NotificationHelper.createNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingAndService()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                activeEmployeeId = intent?.getStringExtra(EXTRA_EMPLOYEE_ID).orEmpty()
                activeEmployeeName = intent?.getStringExtra(EXTRA_EMPLOYEE_NAME) ?: "Instructor"
                activeOwnerUid = intent?.getStringExtra(EXTRA_OWNER_UID)
                    ?: FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                activeArea = ServiceArea.fromRaw(intent?.getStringExtra(EXTRA_AREA))

                if (activeEmployeeId.isBlank() || activeOwnerUid.isBlank()) {
                    Log.w(TAG, "Cannot start tracking without employeeId and authenticated ownerUid")
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (!hasForegroundLocationPermission(this)) {
                    Log.w(TAG, "Location permission missing; stopping tracking service")
                    _telemetry.value = TrackingTelemetry(
                        running = false,
                        employeeId = activeEmployeeId,
                        statusMessage = "Location permission required"
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundWithNotification("Sharing live GPS for nearest-student leads")
                startLocationUpdates()
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startForegroundWithNotification(statusText: String) {
        val notification = NotificationHelper.buildTrackingNotification(
            this,
            activeEmployeeName,
            statusText
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NotificationHelper.TRACKING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NotificationHelper.TRACKING_NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground location service", e)
            stopSelf()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        stopLocationUpdatesOnly()

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15_000L)
            .setMinUpdateIntervalMillis(10_000L)
            .setMinUpdateDistanceMeters(15f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                handleNewLocation(loc)
            }
        }
        locationCallback = callback

        try {
            // Push last known fix immediately for snappy responsiveness
            fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
                if (lastLoc != null) {
                    handleNewLocation(lastLoc)
                }
            }
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            _telemetry.value = _telemetry.value.copy(
                running = true,
                employeeId = activeEmployeeId,
                statusMessage = "Live GPS active"
            )
        } catch (se: SecurityException) {
            Log.e(TAG, "Location SecurityException", se)
            _telemetry.value = TrackingTelemetry(
                running = false,
                employeeId = activeEmployeeId,
                statusMessage = "GPS permission revoked"
            )
            stopTrackingAndService()
        }
    }

    private fun handleNewLocation(location: Location) {
        val now = System.currentTimeMillis()
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.UK).format(Date(now))
        _telemetry.value = TrackingTelemetry(
            running = true,
            employeeId = activeEmployeeId,
            lastLat = location.latitude,
            lastLng = location.longitude,
            lastAccuracyMeters = location.accuracy.toDouble(),
            lastUpdatedMillis = now,
            statusMessage = "Updated at $timeFmt (±${location.accuracy.toInt()}m)"
        )

        val notification = NotificationHelper.buildTrackingNotification(
            this,
            activeEmployeeName,
            "Live GPS updated at $timeFmt · ±${location.accuracy.toInt()}m"
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NotificationHelper.TRACKING_NOTIFICATION_ID, notification)

        serviceScope.launch {
            repository.updateLiveLocation(
                employeeId = activeEmployeeId,
                ownerUid = activeOwnerUid,
                fullName = activeEmployeeName,
                area = activeArea,
                dutyStatus = DutyStatus.ONLINE,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy.toDouble(),
                source = "GPS"
            )
        }
    }

    private fun stopLocationUpdatesOnly() {
        locationCallback?.let { cb ->
            fusedClient.removeLocationUpdates(cb)
        }
        locationCallback = null
    }

    private fun stopTrackingAndService() {
        stopLocationUpdatesOnly()
        _telemetry.value = _telemetry.value.copy(
            running = false,
            statusMessage = "Offline · tracking stopped"
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopLocationUpdatesOnly()
        serviceScope.cancel()
        if (_telemetry.value.running) {
            _telemetry.value = _telemetry.value.copy(running = false, statusMessage = "Stopped")
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "LocationTrackingService"
        const val ACTION_START = "com.example.action.START_TRACKING"
        const val ACTION_STOP = "com.example.action.STOP_TRACKING"
        const val EXTRA_EMPLOYEE_ID = "extra_employee_id"
        const val EXTRA_EMPLOYEE_NAME = "extra_employee_name"
        const val EXTRA_OWNER_UID = "extra_owner_uid"
        const val EXTRA_AREA = "extra_area"

        private val _telemetry = MutableStateFlow(TrackingTelemetry())
        val telemetry: StateFlow<TrackingTelemetry> = _telemetry.asStateFlow()

        fun hasForegroundLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }

        fun hasBackgroundLocationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                hasForegroundLocationPermission(context)
            }
        }

        fun start(
            context: Context,
            employeeId: String,
            employeeName: String,
            ownerUid: String,
            area: ServiceArea
        ) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_EMPLOYEE_ID, employeeId)
                putExtra(EXTRA_EMPLOYEE_NAME, employeeName)
                putExtra(EXTRA_OWNER_UID, ownerUid)
                putExtra(EXTRA_AREA, area.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
