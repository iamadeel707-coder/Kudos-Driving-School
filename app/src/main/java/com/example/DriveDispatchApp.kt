package com.example

import android.app.Application
import android.util.Log
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import java.io.File

class DriveDispatchApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Move filesystem & osmdroid config off the main thread so the first Activity frame isn't delayed.
        appScope.launch {
            try {
                val baseDir = File(cacheDir, "osmdroid").apply { mkdirs() }
                val tileDir = File(baseDir, "tiles").apply { mkdirs() }
                Configuration.getInstance().apply {
                    userAgentValue = packageName
                    osmdroidBasePath = baseDir
                    osmdroidTileCache = tileDir
                }
            } catch (e: Exception) {
                Log.w("DriveDispatchApp", "Failed to configure osmdroid cache directory", e)
            }
            try {
                NotificationHelper.createNotificationChannels(this@DriveDispatchApp)
            } catch (e: Exception) {
                Log.w("DriveDispatchApp", "Failed to create notification channels", e)
            }
        }
    }
}
