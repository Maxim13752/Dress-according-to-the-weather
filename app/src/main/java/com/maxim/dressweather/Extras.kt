package com.maxim.dressweather

import android.content.Context
import android.location.Location
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject

private val hm = DateTimeFormatter.ofPattern("HH:mm")

// «Туда и обратно»: два выхода и что взять с собой, плюс советы по осадкам и ветру
@Composable
internal fun RoundTripCard(points: List<HourForecast>, age: String, cold: String, bias: Float) {
    if (points.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    var there by remember { mutableIntStateOf(0) }
    var back by remember { mutableIntStateOf(9) }
    val safeThere = there.coerceIn(0, points.lastIndex)
    val safeBack = back.coerceAtLeast(safeThere).coerceIn(0, points.lastIndex)
    val a = points[safeThere]
    val b = points[safeBack]
    fun temp(h: HourForecast) = adjustedTemp(h.feelsLike, age, cold) - bias

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().jelly { expanded = !expanded }.clickable { expanded = !expanded }.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Туда и обратно", color = White, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(
                    if (expanded) "Настроить время обоих выходов" else "Время выхода и возвращения",
                    color = Muted,
                    fontSize = 11.sp
                )
            }
            Text(if (expanded) "Свернуть  ▴" else "Подробнее  ▾", color = Accent, fontSize = 12.sp)
        }
        if (expanded) {
            HorizontalDivider(color = White.copy(alpha = 0.12f))
            listOf(Triple("Выход", a, true), Triple("Обратно", b, false)).forEach { (label, hour, first) ->
                fun move(step: Int) {
                    if (first) {
                        there = (there + step).coerceIn(0, points.lastIndex)
                        if (back < there) back = there
                    } else {
                        back = (back + step).coerceIn(there, points.lastIndex)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$label в ${hour.time.format(hm)}", color = White, modifier = Modifier.weight(1f))
                    JellyTextButton(onClick = { move(-1) }) { Text("−", color = Accent, fontSize = 22.sp) }
                    JellyTextButton(onClick = { move(1) }) { Text("+", color = Accent, fontSize = 22.sp) }
                }
                Text(WeatherWidget.shortOutfit(temp(hour)), color = Muted, fontSize = 14.sp)
            }
            Text(
                "Итоговый комплект рассчитан по более холодному выходу: " +
                    (if (temp(a) <= temp(b)) "отправление " + a.time.format(hm) else "возвращение " + b.time.format(hm)) + ".",
                color = Accent,
                fontSize = 12.sp
            )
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


internal data class PlannedEvent(
    val title: String,
    val date: LocalDate,
    val start: LocalTime,
    val durationMinutes: Int,
    val notifyBefore: Boolean = false
) {
    val startDateTime get() = date.atTime(start)
    val endDateTime get() = startDateTime.plusMinutes(durationMinutes.toLong())
    fun overlaps(other: PlannedEvent): Boolean =
        startDateTime < other.endDateTime && other.startDateTime < endDateTime
    fun display(): String {
        val endLabel = endDateTime.format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))
        return "$title · ${date.format(DateTimeFormatter.ofPattern("dd.MM"))} ${start.format(hm)}–$endLabel"
    }
}

internal object PlannedEventStore {
    fun load(context: Context): List<PlannedEvent> = runCatching {
        val array = JSONArray(context.widgetPrefs().getString("planned_events", "[]"))
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            PlannedEvent(
                item.getString("title"),
                LocalDate.parse(item.getString("date")),
                LocalTime.parse(item.getString("start")),
                item.getInt("duration"),
                item.optBoolean("notifyBefore", false)
            )
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, events: List<PlannedEvent>) {
        val array = JSONArray()
        events.forEach { event ->
            array.put(JSONObject()
                .put("title", event.title)
                .put("date", event.date.toString())
                .put("start", event.start.toString())
                .put("duration", event.durationMinutes)
                .put("notifyBefore", event.notifyBefore))
        }
        context.widgetPrefs().edit().putString("planned_events", array.toString()).apply()
    }
}
