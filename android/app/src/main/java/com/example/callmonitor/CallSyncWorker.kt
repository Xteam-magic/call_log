package com.example.callmonitor

import android.content.Context
import android.provider.CallLog
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

class CallSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("call_monitor", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("consent", false)) return@withContext Result.success()
        if (applicationContext.checkSelfPermission("android.permission.READ_CALL_LOG") != 0) return@withContext Result.success()

        val server = prefs.getString("server_url", null)?.removeSuffix("/") ?: return@withContext Result.failure()
        val since = prefs.getLong("last_sync_ms", 0L)
        val batch = JSONArray()
        var maxDate = since

        val projection = arrayOf(
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        applicationContext.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            "date > ?",
            arrayOf(since.toString()),
            "date ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val number = cursor.getString(0) ?: ""
                val type = when (cursor.getInt(1)) {
                    CallLog.Calls.INCOMING_TYPE -> "INCOMING"
                    CallLog.Calls.OUTGOING_TYPE -> "OUTGOING"
                    else -> continue
                }
                val date = cursor.getLong(2)
                val duration = cursor.getLong(3).toInt()
                batch.put(
                    JSONObject()
                        .put("phone_number", number)
                        .put("call_type", type)
                        .put("started_at", Instant.ofEpochMilli(date).toString())
                        .put("duration_seconds", duration)
                )
                if (date > maxDate) maxDate = date
            }
        }

        try {
            if (batch.length() > 0) {
                val response = postJson("$server/api/calls/batch", JSONObject().put("calls", batch).toString())
                if (response !in 200..299) return@withContext Result.retry()
                prefs.edit().putLong("last_sync_ms", maxDate).apply()
                // Generate the latest Excel immediately after a successful upload.
                val exportResponse = postJson("$server/api/export-now", null)
                if (exportResponse !in 200..299) return@withContext Result.retry()
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun postJson(urlString: String, body: String?): Int {
        val conn = URL(urlString).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"
            conn.doOutput = body != null
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }
}
