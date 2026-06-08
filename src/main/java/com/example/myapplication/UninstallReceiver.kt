package com.example.myapplication

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log

class UninstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        
        Log.d("UninstallReceiver", "Uninstall status: $status, message: $statusMessage")

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            confirmIntent?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(this)
            }
            return
        }

        val message = when (status) {
            PackageInstaller.STATUS_SUCCESS -> context.getString(R.string.notification_done)
            PackageInstaller.STATUS_FAILURE_ABORTED -> context.getString(R.string.notification_cancelled)
            PackageInstaller.STATUS_FAILURE_INVALID -> "Invalid package or request"
            PackageInstaller.STATUS_FAILURE_STORAGE -> "Insufficient storage"
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Incompatible package"
            else -> context.getString(R.string.notification_failed) + " (Code: $status)"
        }

        val serviceIntent = Intent(context, ForegroundService::class.java).apply {
            action = ForegroundService.ACTION_UPDATE_NOTIFICATION
            putExtra(ForegroundService.EXTRA_MESSAGE, message)
        }
        context.startService(serviceIntent)

        // Stop service if cancelled and auto-restart is NOT enabled
        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            val autoRestart = prefs.getBoolean("auto_restart_enabled", false)
            if (!autoRestart) {
                Log.d("UninstallReceiver", "Uninstall cancelled and auto-restart disabled. Stopping service.")
                context.stopService(Intent(context, ForegroundService::class.java))
            }
        }
    }
}
