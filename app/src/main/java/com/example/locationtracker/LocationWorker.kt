package com.example.locationtracker

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class LocationWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val SCRIPT_URL = "https://script.google.com/macros/s/AKfycbxvzJdjkL6eS7fNQaRwInr3w7ISjMnqEeGksHQKu0hySoPov7eiKhXH7v8XSnSwvF1L/exec"
    }

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(applicationContext)
            val cancellationToken = CancellationTokenSource()

            val location: Location? = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationToken.token
            ).await()

            if (location != null) {
                val isLivePing = checkIfLivePingRequested()
                sendToGoogleSheet(location.latitude, location.longitude, isLivePing)
                return@withContext Result.success()
            } else {
                return@withContext Result.retry()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext Result.retry()
        }
    }

    private fun checkIfLivePingRequested(): Boolean {
        return try {
            val url = URL("$SCRIPT_URL?action=check_live")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.instanceFollowRedirects = true
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            body.contains("\"liveRequested\":true")
        } catch (e: Exception) {
            false
        }
    }

    private fun sendToGoogleSheet(lat: Double, lng: Double, isLive: Boolean = false) {
        val liveParam = if (isLive) "&live=1" else ""
        val urlString = "$SCRIPT_URL?lat=$lat&lng=$lng$liveParam"
        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.instanceFollowRedirects = true

        val code = connection.responseCode
        connection.disconnect()
        if (code != HttpURLConnection.HTTP_OK) {
            throw RuntimeException("HTTP error: $code")
        }
    }
}
