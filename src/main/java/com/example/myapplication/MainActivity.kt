package com.example.myapplication

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.myapplication.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val PREFS_NAME = "app_prefs"
    private val AUTO_CLICK_KEY = "auto_click_enabled"
    private val AUTO_RESTART_KEY = "auto_restart_enabled"
    private val TARGET_HOUR_KEY = "target_hour"
    private val TARGET_MINUTE_KEY = "target_minute"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupUI()
        requestPermissions()
    }

    private fun setupUI() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val savedHour = prefs.getInt(TARGET_HOUR_KEY, ForegroundService.TARGET_HOUR)
        val savedMinute = prefs.getInt(TARGET_MINUTE_KEY, ForegroundService.TARGET_MINUTE)

        updateTimeText(savedHour, savedMinute)

        binding.btnSelectTime.setOnClickListener {
            TimePickerDialog(this, { _, hour, minute ->
                prefs.edit()
                    .putInt(TARGET_HOUR_KEY, hour)
                    .putInt(TARGET_MINUTE_KEY, minute)
                    .putInt("last_trigger_date", -1) // Reset to allow testing same-day changes
                    .apply()
                updateTimeText(hour, minute)
            }, savedHour, savedMinute, true).show()
        }

        binding.switchAutoClick.isChecked = prefs.getBoolean(AUTO_CLICK_KEY, false)
        binding.switchAutoClick.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(AUTO_CLICK_KEY, isChecked).apply()
        }

        binding.switchAutoRestart.isChecked = prefs.getBoolean(AUTO_RESTART_KEY, false)
        binding.switchAutoRestart.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(AUTO_RESTART_KEY, isChecked).apply()
        }

        binding.btnStartService.setOnClickListener {
            val intent = Intent(this, ForegroundService::class.java)
            if (binding.btnStartService.text == getString(R.string.start_service)) {
                ContextCompat.startForegroundService(this, intent)
                binding.btnStartService.text = getString(R.string.stop_service)
                binding.tvStatus.text = getString(R.string.status_running)
            } else {
                stopService(intent)
                binding.btnStartService.text = getString(R.string.start_service)
                binding.tvStatus.text = getString(R.string.status_stopped)
            }
        }

        binding.btnAccessibilitySettings.setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }
    }

    private fun updateTimeText(hour: Int, minute: Int) {
        binding.tvTimeInfo.text = getString(R.string.target_time_format, hour, minute)
    }

    private fun requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }
}