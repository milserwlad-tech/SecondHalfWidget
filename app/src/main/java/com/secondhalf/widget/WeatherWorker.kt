package com.secondhalf.widget

import android.content.Context
import android.location.Geocoder
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class WeatherWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val prefs = applicationContext.getSharedPreferences("secondhalf", Context.MODE_PRIVATE)
            val lat = prefs.getString("lat", null) ?: return@withContext Result.success()
            val lon = prefs.getString("lon", null) ?: return@withContext Result.success()
            val place = reverseName(lat, lon)
            val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,weather_code&forecast_days=4&timezone=auto")
            val json = JSONObject(readUrl(url))
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            val tempsMax = daily.getJSONArray("temperature_2m_max")
            val tempsMin = daily.getJSONArray("temperature_2m_min")
            val code = current.getInt("weather_code")
            val todayMax = tempsMax.getDouble(0).toInt().toString()
            val todayMin = tempsMin.getDouble(0).toInt().toString()
            val tomorrow = "Завтра  ${tempsMin.getDouble(1).toInt()}°/${tempsMax.getDouble(1).toInt()}°"
            val next = "Послезавтра  ${tempsMin.getDouble(2).toInt()}°/${tempsMax.getDouble(2).toInt()}°"
            prefs.edit()
                .putString("temp", current.getDouble("temperature_2m").toInt().toString())
                .putString("condition", weatherText(code))
                .putString("place", place)
                .putString("low", todayMin)
                .putString("high", todayMax)
                .putString("forecast", "$tomorrow\n$next")
                .apply()
            val manager = AppWidgetManager.getInstance(applicationContext)
            val ids = manager.getAppWidgetIds(ComponentName(applicationContext, SecondHalfWidgetProvider::class.java))
            ids.forEach { SecondHalfWidgetProvider.updateWidget(applicationContext, manager, it) }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseName(lat: String, lon: String): String {
        return try {
            val geocoder = Geocoder(applicationContext, Locale("ru", "RU"))
            val addresses = geocoder.getFromLocation(lat.toDouble(), lon.toDouble(), 1)
            val address = addresses?.firstOrNull()
            address?.locality
                ?: address?.subAdminArea
                ?: address?.adminArea
                ?: "Моё местоположение"
        } catch (_: Exception) {
            "Моё местоположение"
        }
    }

    private fun readUrl(url: URL): String {
        val connection = (url.openConnection() as HttpURLConnection)
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("User-Agent", "SecondHalfWidget/0.1")
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }

    private fun weatherText(code: Int): String = when (code) {
        0 -> "Ясно"
        1, 2 -> "Переменная облачность"
        3 -> "Облачно"
        45, 48 -> "Туман"
        51, 53, 55, 56, 57 -> "Морось"
        61, 63, 65, 66, 67 -> "Дождь"
        71, 73, 75, 77 -> "Снег"
        80, 81, 82 -> "Ливень"
        85, 86 -> "Снегопад"
        95, 96, 99 -> "Гроза"
        else -> "Погода"
    }

    companion object {
        fun enqueueOneTime(context: Context) {
            WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<WeatherWorker>().build())
        }
    }
}
