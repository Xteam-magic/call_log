package com.example.callmonitor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("call_monitor", Context.MODE_PRIVATE) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) enableMonitoring() else status("مجوز سابقه تماس رد شد؛ برنامه غیرفعال است.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val saved = prefs.getString("server_url", "http://192.168.1.10:8000")
        findViewById<EditText>(R.id.serverUrl).setText(saved)
        findViewById<Button>(R.id.start).setOnClickListener { requestAccess() }

        if (prefs.getBoolean("consent", false) &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            status("دسترسی قبلاً تأیید شده است. مانیتورینگ فعال است.")
        }
    }

    private fun requestAccess() {
        val server = findViewById<EditText>(R.id.serverUrl).text.toString().trim().removeSuffix("/")
        if (server.isBlank() || !(server.startsWith("http://") || server.startsWith("https://"))) {
            status("آدرس سرور را مثل http://192.168.1.10:8000 وارد کنید.")
            return
        }
        prefs.edit().putString("server_url", server).apply()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            enableMonitoring()
        } else {
            status("لطفاً در پنجره خود Android مجوز سابقه تماس را دستی تأیید کنید.")
            permissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
        }
    }

    private fun enableMonitoring() {
        prefs.edit().putBoolean("consent", true).apply()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // One immediate sync for installation/testing.
        WorkManager.getInstance(this).enqueueUniqueWork(
            "call-sync-immediate",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<CallSyncWorker>().setConstraints(constraints).build()
        )

        // Then continue with the requested 3-hour cycle.
        val periodic = PeriodicWorkRequestBuilder<CallSyncWorker>(3, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "call-sync-3h",
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic
        )
        status("فعال شد. یک همگام‌سازی فوری انجام می‌شود و سپس چرخه هر ۳ ساعت ادامه پیدا می‌کند.")
    }

    private fun status(text: String) {
        findViewById<TextView>(R.id.status).text = text
    }
}
