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
                sendToGoogleSheet(location.latitude, location.longitude)
                return@withContext Result.success()
            } else {
                return@withContext Result.retry()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext Result.retry()
        }
    }

    private fun sendToGoogleSheet(lat: Double, lng: Double) {
        val urlString = "$SCRIPT_URL?lat=$lat&lng=$lng"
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
