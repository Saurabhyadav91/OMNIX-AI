package com.example.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class WeatherSnapshot(
    val cityName: String,
    val country: String,
    val temperatureC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val weatherCode: Int
) {
    fun conditionLabel(isHindi: Boolean): String = when (weatherCode) {
        0 -> if (isHindi) "साफ़ आसमान" else "Clear Sky"
        1, 2, 3 -> if (isHindi) "हल्के बादल" else "Partly Cloudy"
        45, 48 -> if (isHindi) "कोहरा / धुंध" else "Foggy"
        51, 53, 55, 61, 63, 65 -> if (isHindi) "बारिश" else "Rain"
        71, 73, 75 -> if (isHindi) "बर्फबारी" else "Snow"
        80, 81, 82 -> if (isHindi) "तेज़ बौछार" else "Rain Showers"
        95, 96, 99 -> if (isHindi) "आंधी-तूफ़ान" else "Thunderstorm"
        else -> if (isHindi) "सामान्य मौसम" else "Moderate Weather"
    }
}

class WeatherRepository {

    suspend fun fetchWeatherForCity(queryCity: String): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        val cleanCity = queryCity.trim()
        if (cleanCity.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("City name is empty"))
        }
        try {
            val encoded = URLEncoder.encode(cleanCity, "UTF-8")
            val geoJsonText = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
            val geoJson = JSONObject(geoJsonText)
            val results = geoJson.optJSONArray("results")
            if (results == null || results.length() == 0) {
                return@withContext Result.failure(IllegalStateException("City not found: $cleanCity"))
            }
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity)
            val country = first.optString("country", "")

            val weatherJsonText = httpGet(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code"
            )
            val weatherJson = JSONObject(weatherJsonText)
            val current = weatherJson.getJSONObject("current")
            val snapshot = WeatherSnapshot(
                cityName = resolvedName,
                country = country,
                temperatureC = current.optDouble("temperature_2m", 0.0),
                humidityPercent = current.optInt("relative_humidity_2m", 0),
                windKmh = current.optDouble("wind_speed_10m", 0.0),
                weatherCode = current.optInt("weather_code", 0)
            )
            Result.success(snapshot)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun httpGet(urlString: String): String {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9_000
                readTimeout = 9_000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}
