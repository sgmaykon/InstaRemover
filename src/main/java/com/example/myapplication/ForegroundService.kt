package com.example.myapplication

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.util.*

class ForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var isJobRunning = false

    companion object {
        const val CHANNEL_ID = "ForegroundServiceChannel"
        const val NOTIFICATION_ID = 1
        const val TARGET_HOUR = 18 // Default
        const val TARGET_MINUTE = 0
        const val PACKAGE_NAME = "com.instagram.android"
        
        const val ACTION_UPDATE_NOTIFICATION = "com.example.myapplication.UPDATE_NOTIFICATION"
        const val EXTRA_MESSAGE = "extra_message"

        const val PREFS_NAME = "app_prefs"
        const val TARGET_HOUR_KEY = "target_hour"
        const val TARGET_MINUTE_KEY = "target_minute"
        const val LAST_TRIGGER_DATE_KEY = "last_trigger_date"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UPDATE_NOTIFICATION) {
            val message = intent.getStringExtra(EXTRA_MESSAGE) ?: getString(R.string.notification_content)
            updateNotification(message)
            return START_STICKY
        }

        val notification = createNotification(getString(R.string.notification_content))
        startForeground(NOTIFICATION_ID, notification)

        if (!isJobRunning) {
            startCheckingTime()
        }

        return START_STICKY
    }

    private fun startCheckingTime() {
        isJobRunning = true
        serviceScope.launch {
            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            while (isActive) {
                val calendar = Calendar.getInstance()
                val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
                val currentMinute = calendar.get(Calendar.MINUTE)
                val today = calendar.get(Calendar.DAY_OF_YEAR)

                val targetHour = prefs.getInt(TARGET_HOUR_KEY, TARGET_HOUR)
                val targetMinute = prefs.getInt(TARGET_MINUTE_KEY, TARGET_MINUTE)
                val lastTriggerDate = prefs.getInt(LAST_TRIGGER_DATE_KEY, -1)

                val isAfterTargetTime = currentHour > targetHour || (currentHour == targetHour && currentMinute >= targetMinute)
                val hasNotTriggeredToday = lastTriggerDate != today

                if (isAfterTargetTime && hasNotTriggeredToday) {
                    // Update trigger date BEFORE triggering to prevent race conditions
                    prefs.edit().putInt(LAST_TRIGGER_DATE_KEY, today).apply()
                    triggerUninstall()
                }
                delay(10000) // Check every 10 seconds
            }
        }
    }

    private fun triggerUninstall() {
        try {
            val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
            prefs.edit().putBoolean("uninstall_requested", true).apply()

            Log.d("ForegroundService", "Attempting to uninstall $PACKAGE_NAME")
            val packageInstaller = packageManager.packageInstaller
            val intent = Intent(this, UninstallReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            packageInstaller.uninstall(PACKAGE_NAME, pendingIntent.intentSender)
            Log.d("ForegroundService", "Uninstall request submitted")
        } catch (e: Exception) {
            Log.e("ForegroundService", "Error triggering uninstall", e)
            updateNotification(getString(R.string.notification_failed))
        }
    }

    private fun createNotification(content: String): Notification {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0, notificationIntent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(content: String) {
        val notification = createNotification(content)
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Foreground Service Channel",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}