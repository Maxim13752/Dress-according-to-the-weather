package com.maxim.dressweather

import android.content.Context
import android.location.Geocoder
import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Название города по координатам и поиск координат по названию
@Suppress("DEPRECATION")
object Places {
    suspend fun name(context: Context, location: Location): String? = withContext(Dispatchers.IO) {
        runCatching {
            Geocoder(context, Locale("ru")).getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        }.getOrNull()
    }

    suspend fun find(context: Context, query: String): Location? = withContext(Dispatchers.IO) {
        runCatching {
            Geocoder(context, Locale("ru")).getFromLocationName(query, 1)?.firstOrNull()?.let {
                Location("manual").apply { latitude = it.latitude; longitude = it.longitude }
            }
        }.getOrNull()
    }
}

// Последний прогноз на случай отсутствия сети
object ForecastCache {
    fun ageMinutes(context: Context): Long? {
        val saved = runCatching {
            JSONObject(context.widgetPrefs().getString("cache", null)!!).optLong("savedEpoch", 0L)
        }.getOrNull() ?: return null
        if (saved <= 0L) return null
        return ((System.currentTimeMillis() - saved).coerceAtLeast(0L) / 60000L)
    }

    fun save(context: Context, d: WeatherData) {
        val hours = JSONArray()
        d.hours.forEach {
            hours.put(JSONArray(listOf(it.time.toString(), it.temperature, it.feelsLike, it.humidity, it.windKmh, it.precipitationChance, it.code)))
        }
        val json = JSONObject()
            .put("t", d.temperature).put("f", d.feelsLike).put("h", d.humidity).put("w", d.windKmh)
            .put("p", d.precipitationChance).put("d", d.description).put("i", d.icon).put("place", d.place)
            .put("hours", hours)
            .put("saved", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM HH:mm")))
            .put("savedEpoch", System.currentTimeMillis())
        context.widgetPrefs().edit().putString("cache", json.toString()).apply()
    }

    fun load(context: Context): Pair<WeatherData, String>? = runCatching {
        val j = JSONObject(context.widgetPrefs().getString("cache", null)!!)
        val a = j.getJSONArray("hours")
        val now = LocalDateTime.now().minusHours(1)
        val hours = (0 until a.length()).map { a.getJSONArray(it) }.map {
            HourForecast(LocalDateTime.parse(it.getString(0)), it.getDouble(1), it.getDouble(2), it.getInt(3), it.getDouble(4), it.getInt(5), it.getInt(6))
        }.filter { it.time.isAfter(now) }
        require(hours.isNotEmpty())
        WeatherData(j.getDouble("t"), j.getDouble("f"), j.getInt("h"), j.getDouble("w"), j.getInt("p"),
            j.getString("d"), j.getString("i"), j.getString("place"), hours) to j.getString("saved")
    }.getOrNull()
}
