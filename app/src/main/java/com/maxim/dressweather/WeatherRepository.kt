package com.maxim.dressweather

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class HourForecast(
    val time: LocalDateTime,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val windKmh: Double,
    val precipitationChance: Int,
    val code: Int
)

data class WeatherData(
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val windKmh: Double,
    val precipitationChance: Int,
    val description: String,
    val icon: String,
    val place: String,
    val hours: List<HourForecast>
)

object WeatherRepository {
    suspend fun load(location: Location): WeatherData = withContext(Dispatchers.IO) {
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
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val current = json.getJSONObject("current")
            val currentTime = LocalDateTime.parse(current.getString("time"), DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
            val hourly = json.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val temperatures = hourly.getJSONArray("temperature_2m")
            val apparent = hourly.getJSONArray("apparent_temperature")
            val humidity = hourly.getJSONArray("relative_humidity_2m")
            val wind = hourly.getJSONArray("wind_speed_10m")
            val rain = hourly.getJSONArray("precipitation_probability")
            val codes = hourly.getJSONArray("weather_code")
            val points = mutableListOf(
                HourForecast(
                    currentTime,
                    current.getDouble("temperature_2m"),
                    current.getDouble("apparent_temperature"),
                    current.getInt("relative_humidity_2m"),
                    current.getDouble("wind_speed_10m"),
                    0,
                    current.getInt("weather_code")
                )
            )
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
            for (i in 0 until times.length()) {
                val time = LocalDateTime.parse(times.getString(i), formatter)
                if (time.isAfter(currentTime)) {
                    points.add(HourForecast(time, temperatures.getDouble(i), apparent.getDouble(i), humidity.getInt(i), wind.getDouble(i), rain.getInt(i), codes.getInt(i)))
                    if (points.size == 25) break
                }
            }
            val place = String.format(java.util.Locale.US, "%.2f°, %.2f°", location.latitude, location.longitude)
            WeatherData(
                current.getDouble("temperature_2m"),
                current.getDouble("apparent_temperature"),
                current.getInt("relative_humidity_2m"),
                current.getDouble("wind_speed_10m"),
                0,
                weatherDescription(current.getInt("weather_code")),
                weatherIcon(current.getInt("weather_code")),
                place,
                points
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
