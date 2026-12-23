package com.maxim.dressweather

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

data class WeatherData(
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val windKmh: Double,
    val precipitationChance: Int,
    val description: String,
    val icon: String,
    val place: String,
    val coldestFeelsLike: Double,
    val warmestFeelsLike: Double
)

object WeatherRepository {
    suspend fun load(location: Location, startOffsetHours: Int, durationMinutes: Int = 60): WeatherData = withContext(Dispatchers.IO) {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${location.latitude}&longitude=${location.longitude}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability,weather_code,wind_speed_10m" +
                "&forecast_days=2&timezone=auto"
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 12000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val hourly = json.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
            val target = LocalDateTime.now().plusHours(startOffsetHours.toLong()).withMinute(0).withSecond(0).withNano(0)
            var selected = 0
            var best = Long.MAX_VALUE
            for (i in 0 until times.length()) {
                val time = LocalDateTime.parse(times.getString(i), formatter)
                val difference = abs(java.time.Duration.between(target, time).toMinutes())
                if (difference < best) {
                    best = difference
                    selected = i
                }
            }
            val apparent = hourly.getJSONArray("apparent_temperature")
            val end = (selected + maxOf(1, (durationMinutes + 59) / 60)).coerceAtMost(times.length() - 1)
            var coldest = Double.MAX_VALUE
            var warmest = -Double.MAX_VALUE
            for (i in selected..end) { val value = apparent.getDouble(i); coldest = minOf(coldest, value); warmest = maxOf(warmest, value) }
            val code = hourly.getJSONArray("weather_code").getInt(selected)
            val place = String.format(java.util.Locale.US, "%.2f°, %.2f°", location.latitude, location.longitude)
            WeatherData(
                temperature = hourly.getJSONArray("temperature_2m").getDouble(selected),
                feelsLike = hourly.getJSONArray("apparent_temperature").getDouble(selected),
                humidity = hourly.getJSONArray("relative_humidity_2m").getInt(selected),
                windKmh = hourly.getJSONArray("wind_speed_10m").getDouble(selected),
                precipitationChance = hourly.getJSONArray("precipitation_probability").getInt(selected),
                description = weatherDescription(code),
                icon = weatherIcon(code),
                place = place,
                coldestFeelsLike = coldest,
                warmestFeelsLike = warmest
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun weatherDescription(code: Int): String = when (code) {
        0 -> "Ясно"
        1 -> "Преимущественно ясно"
        2 -> "Переменная облачность"
        3 -> "Пасмурно"
        45, 48 -> "Туман"
        in 51..57 -> "Морось"
        in 61..67 -> "Дождь"
        in 71..77 -> "Снег"
        in 80..82 -> "Ливень"
        in 85..86 -> "Снегопад"
        in 95..99 -> "Гроза"
        else -> "Переменная погода"
    }

    private fun weatherIcon(code: Int): String = when (code) {
        0 -> "☀️"
        1, 2 -> "🌤️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        in 51..67, in 80..82 -> "🌧️"
        in 71..77, in 85..86 -> "❄️"
        in 95..99 -> "⛈️"
        else -> "🌥️"
    }
}
