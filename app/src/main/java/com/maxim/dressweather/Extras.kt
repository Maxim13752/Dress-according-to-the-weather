package com.maxim.dressweather

import android.content.Context
import android.location.Location
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter

private val hm = DateTimeFormatter.ofPattern("HH:mm")

// «Туда и обратно»: два выхода и что взять с собой, плюс советы по осадкам и ветру
@Composable
internal fun RoundTripCard(points: List<HourForecast>, age: String, cold: String, bias: Float) {
    if (points.isEmpty()) return
    var there by remember { mutableIntStateOf(0) }
    var back by remember { mutableIntStateOf(9) }
    val a = points[there.coerceIn(0, points.lastIndex)]
    val b = points[back.coerceIn(0, points.lastIndex)]
    fun temp(h: HourForecast) = adjustedTemp(h.feelsLike, age, cold) - bias

    GlassCard {
        SectionTitle("Туда и обратно")
        listOf(Triple("Выход", a, true), Triple("Обратно", b, false)).forEach { (label, hour, first) ->
            fun move(step: Int) {
                if (first) there = (there + step).coerceIn(0, points.lastIndex)
                else back = (back + step).coerceIn(0, points.lastIndex)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$label в ${hour.time.format(hm)}", color = White, modifier = Modifier.weight(1f))
                TextButton(onClick = { move(-1) }) { Text("−", color = Accent, fontSize = 22.sp) }
                TextButton(onClick = { move(1) }) { Text("+", color = Accent, fontSize = 22.sp) }
            }
            Text(WeatherWidget.shortOutfit(temp(hour)), color = Muted, fontSize = 14.sp)
        }
        val difference = temp(b) - temp(a)
        val take = when {
            difference <= -4 -> "Возьми с собой тёплый слой: обратно будет холоднее."
            difference >= 4 -> "Надень слоями: обратно можно будет снять кофту."
            else -> "Одного комплекта хватит на обе дороги."
        }
        Text(take, color = White, fontSize = 14.sp)

        val trip = listOf(a, b)
        val tips = buildList {
            val snow = trip.any { it.code in 71..77 || it.code in 85..86 }
            val rain = trip.any { it.code in 51..67 || it.code in 80..82 || it.precipitationChance > 45 }
            if (snow && trip.any { it.temperature in -2.0..2.0 }) add("Мокрый снег: непромокаемая обувь и капюшон.")
            if (rain) add("Возможен дождь: зонт или капюшон, обувь с защитой от влаги.")
            if (trip.any { it.windKmh >= 25 }) add("Сильный ветер: капюшон и куртка, которую не продувает.")
        }
        tips.forEach { Text(it, color = Accent, fontSize = 13.sp) }
    }
}

data class Favorite(val name: String, val lat: Double, val lon: Double) {
    fun location() = Location("manual").also { it.latitude = lat; it.longitude = lon }
}

object Favorites {
    fun load(context: Context): List<Favorite> =
        context.widgetPrefs().getStringSet("favorites", emptySet())!!.mapNotNull {
            val p = it.split("|")
            if (p.size == 3) Favorite(p[0], p[1].toDouble(), p[2].toDouble()) else null
        }.sortedBy { it.name }

    fun save(context: Context, list: List<Favorite>) {
        context.widgetPrefs().edit().putStringSet("favorites", list.map { "${it.name}|${it.lat}|${it.lon}" }.toSet()).apply()
    }
}
