package com.maxim.dressweather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DressWeatherApp() }
    }
}

private val Ink = Color(0xFF091321)
private val White = Color(0xFFF4F7FC)
private val Muted = Color(0xFFB3C1D2)
private val Mint = Color(0xFF9CE8D5)
private val Sun = Color(0xFFFFCF78)
private val Glass = Color(0x26FFFFFF)
private val GlassBorder = Color(0x38FFFFFF)

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(26.dp))
            .background(Color(0xE817293B))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun DressWeatherApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activity by remember { mutableStateOf("Прогулка") }
    var intensity by remember { mutableStateOf("Умеренная") }
    var durationHoursText by remember { mutableStateOf("2") }
    var durationMinutesText by remember { mutableStateOf("0") }
    var ageGroup by remember { mutableStateOf("Не выбрано") }
    var coldSensitivity by remember { mutableStateOf("Обычно") }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var showPlanner by remember { mutableStateOf(false) }
    var plannedActivities by remember { mutableStateOf(listOf<String>()) }
    var weather by remember { mutableStateOf<WeatherData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Разреши геолокацию, чтобы загрузить почасовой прогноз.") }

    fun loadWeather() {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!allowed) { message = "Нужно разрешить доступ к местоположению."; return }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = try {
            manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        } catch (_: SecurityException) { null }
        if (location == null) { message = "Координаты пока недоступны. Включи геолокацию и попробуй снова."; return }
        loading = true
        scope.launch {
            try {
                weather = WeatherRepository.load(location)
                selectedIndex = 0
                message = ""
            } catch (_: Exception) {
                message = "Не удалось получить прогноз. Проверь подключение к интернету."
            } finally { loading = false }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) loadWeather() else message = "Без разрешения на геолокацию прогноз недоступен."
    }

    val points = weather?.hours.orEmpty()
    val safeIndex = selectedIndex.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val selected = points.getOrNull(safeIndex)
    val duration = ((durationHoursText.toIntOrNull() ?: 0).coerceIn(0, 23) * 60 + (durationMinutesText.toIntOrNull() ?: 0).coerceIn(0, 59)).coerceIn(15, 1440)
    val durationLabel = if (duration % 60 == 0) "${duration / 60} ч" else if (duration < 60) "$duration мин" else "${duration / 60} ч ${duration % 60} мин"
    val endIndex = if (selected != null) (safeIndex + ((duration + 59) / 60)).coerceAtMost(points.lastIndex) else 0
    val outing = if (selected != null) points.subList(safeIndex, endIndex + 1) else emptyList()
    val coldest = outing.minByOrNull { it.feelsLike }
    val warmest = outing.maxByOrNull { it.feelsLike }
    val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Ink, surface = Color(0xFF18283A))) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1D4560), Color(0xFF10263B), Ink)))) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 75.dp, y = 35.dp).size(190.dp).blur(65.dp).background(Color(0x5577C9E9), CircleShape))
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 17.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Text("DRESS WEATHER", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Одежда по погоде", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text("Погода меняется — твой комплект готов заранее.", color = Muted, fontSize = 13.sp)

                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("ПОГОДА СЕЙЧАС", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                            Text(weather?.place ?: "Местоположение не определено", color = Muted, fontSize = 11.sp)
                        }
                        Text(weather?.icon ?: "🌤️", fontSize = 31.sp)
                    }
                    if (weather == null) {
                        Text(if (loading) "Загружаем прогноз…" else message, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 14.dp))
                    } else {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                            Text("${weather!!.temperature.roundToInt()}°", color = White, fontSize = 58.sp, fontWeight = FontWeight.Light)
                            Column(Modifier.padding(bottom = 8.dp)) {
                                Text(weather!!.description, color = White, fontWeight = FontWeight.SemiBold)
                                Text("Ощущается как ${weather!!.feelsLike.roundToInt()}°", color = Muted, fontSize = 12.sp)
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Metric("Влажность", "${weather!!.humidity}%")
                            Metric("Ветер", "${weather!!.windKmh.roundToInt()} км/ч")
                            Metric("Осадки", "${weather!!.precipitationChance}%")
                        }
                    }
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (granted) loadWeather() else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                        },
                        enabled = !loading, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)
                    ) { Text(if (loading) "Загрузка…" else "⌖  Обновить погоду", fontWeight = FontWeight.Bold) }
                }

                GlassCard {
                    Text("Профиль комфорта", color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Возраст и привычная чувствительность к холоду уточняют рекомендации.", color = Muted, fontSize = 11.sp)
                    ChoiceGroup("Возраст", listOf("До 12", "13–17", "18–64", "65+"), ageGroup) { ageGroup = it }
                    ChoiceGroup("Как обычно переносишь холод?", listOf("Мёрзну", "Обычно", "Не мёрзну"), coldSensitivity) { coldSensitivity = it }
                }

                GlassCard {
                    Text("Прогноз на 23 часа", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Передвигай солнце и выбирай конкретное время.", color = Muted, fontSize = 12.sp)
                    if (points.isNotEmpty() && selected != null) {
                        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(selected.time.format(timeFormat), color = Sun, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                                Text(if (safeIndex == 0) "Сейчас" else "Выбранный час", color = Muted, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${selected.temperature.roundToInt()}°", color = White, fontSize = 31.sp, fontWeight = FontWeight.Light)
                                Text("ощущается ${selected.feelsLike.roundToInt()}°", color = Muted, fontSize = 11.sp)
                            }
                        }
                        TemperatureCurve(points)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(points.first().time.format(timeFormat), color = Muted, fontSize = 10.sp)
                            Text(points.last().time.format(timeFormat), color = Muted, fontSize = 10.sp)
                        }
                        Slider(
                            value = safeIndex.toFloat(), onValueChange = { selectedIndex = it.roundToInt().coerceIn(0, points.lastIndex) },
                            valueRange = 0f..points.lastIndex.toFloat().coerceAtLeast(1f),
                            steps = (points.size - 2).coerceAtLeast(0),
                            colors = SliderDefaults.colors(thumbColor = Sun, activeTrackColor = Sun, inactiveTrackColor = Color.White.copy(alpha = 0.16f))
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("☀  ${selected.time.format(timeFormat)}", color = Sun, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Влажность ${selected.humidity}%  ·  ветер ${selected.windKmh.roundToInt()} км/ч", color = Muted, fontSize = 10.sp)
                        }
                        Text("Цвет линии: синий — холоднее, красный — теплее.", color = Muted, fontSize = 10.sp)
                    } else {
                        Text("Загрузи прогноз, чтобы увидеть температуру по часам.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
                    }
                }

                GlassCard {
                    Text("Твои планы", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    ChoiceGroup("Активность", listOf("Прогулка", "Бег", "Велосипед", "Учёба", "Отдых"), activity) { activity = it }
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Продолжительность выхода", color = Muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = durationHoursText, onValueChange = { durationHoursText = it.filter(Char::isDigit).take(2) }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = { Text("ч", color = Muted) }, shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White, focusedBorderColor = Mint, unfocusedBorderColor = GlassBorder))
                            OutlinedTextField(value = durationMinutesText, onValueChange = { durationMinutesText = it.filter(Char::isDigit).take(2) }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = { Text("мин", color = Muted) }, shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White, focusedBorderColor = Mint, unfocusedBorderColor = GlassBorder))
                        }
                    }
                    ChoiceGroup("Интенсивность", listOf("Лёгкая", "Умеренная", "Высокая"), intensity) { intensity = it }
                    if (selected != null && coldest != null && warmest != null) {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            TemperatureInfo(Modifier.weight(1f), "Самое холодное", "${coldest.feelsLike.roundToInt()}°", coldest.time.format(timeFormat), Color(0xFF8DC9F5))
                            TemperatureInfo(Modifier.weight(1f), "Самое тёплое", "${warmest.feelsLike.roundToInt()}°", warmest.time.format(timeFormat), Color(0xFFFFA18F))
                        }
                    }
                }

                OutfitRecommendation(activity, intensity, selected, coldest, warmest, ageGroup, coldSensitivity)
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("План дня", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showPlanner = !showPlanner }) { Text(if (showPlanner) "Скрыть" else "Открыть", color = Mint) }
                    }
                    if (showPlanner) {
                        Text("Добавь занятие на выбранное время и с выбранной длительностью.", color = Muted, fontSize = 12.sp)
                        Button(onClick = { plannedActivities = plannedActivities + "${activity} · ${selected?.time?.format(timeFormat) ?: "время не выбрано"} · ${durationLabel}" }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("＋ Добавить занятие") }
                        plannedActivities.forEachIndexed { index, item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item, color = White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { plannedActivities = plannedActivities.filterIndexed { i, _ -> i != index } }) { Text("Убрать", color = Muted) }
                            }
                        }
                    }
                }
                Text("Прогноз Open-Meteo · рекомендации ориентируются на выбранное время и весь период выхода.", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun TemperatureCurve(points: List<HourForecast>) {
    if (points.size < 2) return
    val min = minOf(-20.0, points.minOf { it.feelsLike })
    val max = maxOf(20.0, points.maxOf { it.feelsLike })
    Canvas(Modifier.fillMaxWidth().height(104.dp).padding(vertical = 8.dp)) {
        val left = 5f
        val right = size.width - 5f
        val top = 8f
        val bottom = size.height - 10f
        val coords = points.mapIndexed { index, point ->
            val x = left + (right - left) * index / (points.size - 1).toFloat()
            val normalized = ((point.feelsLike - min) / (max - min)).toFloat().coerceIn(0f, 1f)
            Offset(x, bottom - normalized * (bottom - top))
        }
        val path = Path().apply { moveTo(coords.first().x, coords.first().y); coords.drop(1).forEach { lineTo(it.x, it.y) } }
        for (i in 0 until coords.lastIndex) {
            val a = points[i].feelsLike
            val b = points[i + 1].feelsLike
            val color = temperatureColor((a + b) / 2.0)
            drawLine(color, coords[i], coords[i + 1], strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        }
        coords.forEachIndexed { index, point ->
            if (index % 3 == 0 || index == coords.lastIndex) drawCircle(Color.White.copy(alpha = 0.55f), radius = 2.2.dp.toPx(), center = point)
        }
    }
}

private fun temperatureColor(temp: Double): Color {
    val stops = listOf(
        -20.0 to Color(0xFF2588E8),
        -10.0 to Color(0xFF62B6E8),
        0.0 to Color(0xFF9CCBD4),
        10.0 to Color(0xFFE0D2B6),
        20.0 to Color(0xFFE98E79),
        30.0 to Color(0xFFD95B58)
    )
    val value = temp.coerceIn(-20.0, 30.0)
    val pair = stops.zipWithNext().firstOrNull { value >= it.first.first && value <= it.second.first } ?: stops.zipWithNext().last()
    val fraction = ((value - pair.first.first) / (pair.second.first - pair.first.first)).toFloat()
    return androidx.compose.ui.graphics.lerp(pair.first.second, pair.second.second, fraction)
}

@Composable
private fun Metric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Muted, fontSize = 10.sp)
        Text(value, color = White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun TemperatureInfo(modifier: Modifier, label: String, value: String, time: String, tint: Color) {
    Column(modifier.clip(RoundedCornerShape(17.dp)).background(tint.copy(alpha = 0.10f)).border(1.dp, tint.copy(alpha = 0.24f), RoundedCornerShape(17.dp)).padding(11.dp)) {
        Text(label, color = Muted, fontSize = 10.sp)
        Text(value, color = tint, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(time, color = White, fontSize = 11.sp)
    }
}

@Composable
private fun ChoiceGroup(title: String, values: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, color = Muted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            values.forEach { value ->
                val active = value == selected
                Surface(
                    onClick = { onSelect(value) }, modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = if (active) Mint.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.07f),
                    border = if (active) null else androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 3.dp, vertical = 8.dp)) {
                        Text(value, color = if (active) Ink else White, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun OutfitRecommendation(activity: String, intensity: String, selected: HourForecast?, coldest: HourForecast?, warmest: HourForecast?, ageGroup: String, coldSensitivity: String) {
    val rawTemp = coldest?.feelsLike ?: selected?.feelsLike ?: 12.0
    val ageCaution = if (ageGroup == "До 12" || ageGroup == "65+") 2.0 else 0.0
    val sensitivity = when (coldSensitivity) { "Мёрзну" -> 3.0; "Не мёрзну" -> -1.5; else -> 0.0 }
    val temp = rawTemp - ageCaution - sensitivity
    val wind = coldest?.windKmh ?: selected?.windKmh ?: 0.0
    val rain = coldest?.precipitationChance ?: selected?.precipitationChance ?: 0
    val sport = activity == "Бег" || activity == "Велосипед"
    val active = sport && intensity == "Высокая"
    val hot = temp >= 30
    val veryWarm = temp >= 25
    val warm = temp >= 20
    val mild = temp >= 15
    val cool = temp >= 10
    val chilly = temp >= 5
    val nearZero = temp >= 0
    val lightFreeze = temp >= -5
    val moderateFreeze = temp >= -10
    val coldFreeze = temp >= -15
    val severeFreeze = temp >= -20

    val top = when {
        hot -> "Очень лёгкая дышащая футболка"
        veryWarm -> "Лёгкая футболка"
        warm -> "Футболка или тонкий лонгслив"
        mild -> "Футболка или лонгслив"
        cool -> "Лонгслив или тонкая кофта"
        chilly -> "Свитшот или джемпер"
        nearZero -> "Тёплый джемпер или флисовая кофта"
        lightFreeze -> "Свитер или флис по ощущениям"
        moderateFreeze -> "Тёплая кофта; свитер не обязателен под тёплой курткой"
        coldFreeze -> "Тёплый средний слой по свойствам куртки"
        severeFreeze -> "Утепляющий слой; при долгом выходе дополнительный слой"
        else -> "Несколько тёплых слоёв; термобельё по ситуации"
    }
    val jacket = when {
        hot -> "Без куртки; тень и защита от солнца"
        veryWarm -> "Обычно без куртки"
        warm -> if (wind > 25 || rain > 45) "Лёгкая ветро- и влагозащитная куртка" else "Без куртки или очень лёгкий верх"
        mild -> if (wind > 25 || rain > 45) "Лёгкая куртка от ветра и дождя" else "Лёгкая куртка по ветру"
        cool -> "Лёгкая весенняя куртка"
        chilly -> "Весенняя куртка; при ветре утеплённая"
        nearZero -> "Утеплённая демисезонная куртка"
        lightFreeze -> "Тёплая демисезонная или облегчённая зимняя куртка"
        moderateFreeze -> "Зимняя куртка или очень тёплая демисезонная"
        coldFreeze -> "Хорошо утеплённая зимняя куртка"
        severeFreeze -> "Тёплая зимняя куртка с защитой от ветра"
        else -> "Одежда для сильного мороза; защита лица и открытых участков"
    }
    val hat = when {
        temp <= -15 -> "Тёплая шапка, закрывающая уши"
        temp <= -5 -> "Шапка, закрывающая уши"
        temp <= 2 && wind >= 15 -> "Лёгкая тёплая шапка из-за ветра"
        temp <= 7 && (wind >= 20 || (coldest != null && warmest != null && coldest.time != warmest.time)) -> "Лёгкая шапка по ветру и длительности"
        else -> "Шапка обычно не нужна"
    }
    val gloves = when {
        temp <= -5 -> "Тёплые перчатки или варежки"
        temp <= 3 && wind >= 15 -> "Перчатки по ветру"
        else -> "Перчатки обычно не нужны"
    }
    val lower = when {
        temp <= -20 -> "Утеплённые зимние брюки; при долгом выходе дополнительный слой"
        temp <= -10 -> "Плотные тёплые брюки"
        temp <= -5 -> "Плотные брюки"
        temp <= 5 -> "Обычные плотные брюки"
        temp <= 15 -> "Джинсы или обычные брюки"
        temp <= 24 -> "Лёгкие брюки или шорты по ситуации"
        else -> "Лёгкие свободные шорты или брюки"
    }
    val shoes = when {
        temp <= -10 -> "Утеплённая зимняя обувь с нескользящей подошвой"
        temp <= 0 -> "Закрытая обувь; при снеге утеплённая"
        rain > 45 -> "Влагозащитная закрытая обувь"
        else -> "Лёгкая обувь по сезону"
    }
    val accessories = if (hot) "Вода и головной убор от солнца" else hat + "; " + gloves + "; шарф при ветре"
    val middle = if (active && temp > -10) "Не перегревайся: можно выбрать более лёгкий средний слой" else top
    GlassCard {
        Text("КОМПЛЕКТ ПО ПОГОДЕ", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text("Для «" + activity + "»", color = White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Расчётная температура с учётом профиля: " + temp.roundToInt() + "°", color = Muted, fontSize = 11.sp)
        RecommendationLine("01", "Верхний слой одежды", middle)
        RecommendationLine("02", "Куртка", jacket)
        RecommendationLine("03", "Низ и обувь", lower + "; " + shoes)
        RecommendationLine("04", "Голова и аксессуары", accessories)
        if (selected != null && coldest != null && warmest != null) {
            Text("За выход: " + coldest.feelsLike.roundToInt() + "° в " + coldest.time.format(DateTimeFormatter.ofPattern("HH:mm")) + " — " + warmest.feelsLike.roundToInt() + "° в " + warmest.time.format(DateTimeFormatter.ofPattern("HH:mm")) + ".", color = Muted, fontSize = 11.sp)
            if (warmest.feelsLike - coldest.feelsLike >= 7) Text("Температура заметно изменится: предусмотрена возможность снять или добавить слой.", color = Mint, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ClothingTile(modifier: Modifier, label: String, item: String, emoji: String) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.07f)).border(1.dp, GlassBorder, RoundedCornerShape(16.dp)).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 30.sp)
        Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(item, color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp)
    }
}

@Composable
private fun RecommendationLine(number: String, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).background(Mint.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
            Text(number, color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Column {
            Text(title, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
    }
}
