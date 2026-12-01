package com.secondhalf.widget

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.gms.location.LocationServices
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            saveLocationAndStart()
        } else {
            status("Нет разрешения на местоположение. Можно задать город позже в настройках приложения.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.enable_location).setOnClickListener { requestLocation() }
        findViewById<Button>(R.id.refresh_weather).setOnClickListener {
            WeatherWorker.enqueueOneTime(this)
            status("Запрошено обновление погоды.")
        }
        scheduleWeather()
        if (hasLocationPermission()) saveLocationAndStart()
    }

    private fun requestLocation() {
        if (hasLocationPermission()) saveLocationAndStart()
        else requestPermission.launch(arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        ))
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun saveLocationAndStart() {
        val client = LocationServices.getFusedLocationProviderClient(this)
        try {
            client.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    getSharedPreferences("secondhalf", MODE_PRIVATE).edit()
                        .putString("lat", location.latitude.toString())
                        .putString("lon", location.longitude.toString())
                        .apply()
                    WeatherWorker.enqueueOneTime(this)
                    status("Местоположение сохранено. Погода обновляется автоматически.")
                } else {
                    status("Пока не удалось получить последнее местоположение. Включи геолокацию и нажми ещё раз.")
                }
            }.addOnFailureListener {
                status("Не удалось получить местоположение: ${it.localizedMessage}")
            }
        } catch (_: SecurityException) {
            status("Нет разрешения на местоположение.")
        }
    }

    private fun scheduleWeather() {
        val request = PeriodicWorkRequestBuilder<WeatherWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "secondhalf_weather", ExistingPeriodicWorkPolicy.UPDATE, request
        )
    }

    private fun status(message: String) {
        findViewById<TextView>(R.id.status).text = message
    }
}
