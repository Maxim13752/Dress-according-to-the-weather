package com.maxim.dressweather

import android.Manifest
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.contentDescription
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.coroutineScope
import kotlin.math.abs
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DressWeatherApp() }
    }
}

private val Ink = Color(0xFF0B1020)
private val White = Color(0xFFFFFFFF)
private val Muted = Color(0xB8EBF0FF)
private val Accent = Color(0xFFA8D8FF)
private val Sun = Color(0xFFFFD27A)

// Стекло: полупрозрачная заливка и блик по краю, ярче сверху слева
private fun Modifier.liquidGlass(shape: Shape, strength: Float = 1f): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.13f * strength), Color.White.copy(alpha = 0.06f * strength))))
    .border(
        1.dp,
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.24f))),
        shape
    )

private val LocalHaze = staticCompositionLocalOf<HazeState> { error("HazeState не задан") }

// Настоящее размытие фона (Android 12+), на старых версиях — плотная полупрозрачная подложка
private val FrostStyle = HazeStyle(
    backgroundColor = Ink,
    tints = listOf(HazeTint(Color.White.copy(alpha = 0.04f))),
    blurRadius = 32.dp,
    noiseFactor = 0.04f,
    fallbackTint = HazeTint(Color(0xB31B2748))
)

@Composable
private fun Modifier.frostedGlass(shape: Shape, strength: Float = 1f): Modifier =
    clip(shape).hazeEffect(state = LocalHaze.current, style = FrostStyle).liquidGlass(shape, strength)

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(32.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp)
}

@Composable
private fun GlassButton(text: String, onClick: () -> Unit, enabled: Boolean = true, frosted: Boolean = true) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).then(if (frosted) Modifier.frostedGlass(CircleShape, 1.4f) else Modifier.liquidGlass(CircleShape, 1.4f)).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (enabled) White else Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

// Мягкие цветовые пятна под стеклом (работают и на старых Android, в отличие от blur)
private fun Modifier.sky(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF22406E), Color(0xFF17213F), Ink)))
    fun glow(color: Color, x: Float, y: Float, r: Float) {
        val center = Offset(size.width * x, size.height * y)
        val radius = size.width * r
        drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)
    }
    glow(Color(0x995AB4F0), 0.95f, 0.08f, 0.85f)
    glow(Color(0x668B6FE8), 0.0f, 0.42f, 0.90f)
    glow(Color(0x55F09A78), 1.0f, 0.72f, 0.80f)
    glow(Color(0x4442C4B4), 0.1f, 0.98f, 0.85f)
    fun orb(from: Color, to: Color, x: Float, y: Float, r: Float) {
        val center = Offset(size.width * x, size.height * y)
        val radius = size.width * r
        drawCircle(Brush.linearGradient(listOf(from, to), center - Offset(radius, radius), center + Offset(radius, radius)), radius, center)
    }
    orb(Color(0xFF8FD6FF), Color(0xFF4A6CF0), 0.90f, 0.17f, 0.20f)
    orb(Color(0xFFB79BFF), Color(0xFF5B45C9), 0.04f, 0.47f, 0.27f)
    orb(Color(0xFFFFC08A), Color(0xFFE96A7D), 0.96f, 0.70f, 0.24f)
    orb(Color(0xFF7CE8D2), Color(0xFF2479A8), 0.14f, 0.91f, 0.19f)
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var menuOpen by remember { mutableStateOf(false) }
    var openSheet by remember { mutableStateOf<String?>(null) }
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

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Ink, surface = Color(0xFF18223C))) {
        val hazeState = remember { HazeState() }
        CompositionLocalProvider(LocalHaze provides hazeState) {
        openSheet?.let { sheet ->
            ModalBottomSheet(
                onDismissRequest = { openSheet = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                containerColor = Color(0xFF1B2746)
            ) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionTitle(sheet)
                    if (sheet == "Профиль комфорта") {
                        Text("Возраст и привычная чувствительность к холоду уточняют рекомендации.", color = Muted, fontSize = 13.sp)
                        ChoiceGroup("Возраст", listOf("До 12", "13–17", "18–64", "65+"), ageGroup) { ageGroup = it }
                        ChoiceGroup("Как обычно переносишь холод?", listOf("Мёрзну", "Обычно", "Не мёрзну"), coldSensitivity) { coldSensitivity = it }
                    } else {
                        Text("Добавь занятие на выбранное время и с выбранной длительностью.", color = Muted, fontSize = 13.sp)
                        GlassButton(text = "Добавить занятие", frosted = false, onClick = { plannedActivities = plannedActivities + "${activity} · ${selected?.time?.format(timeFormat) ?: "время не выбрано"} · ${durationLabel}" })
                        plannedActivities.forEachIndexed { index, item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item, color = White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { plannedActivities = plannedActivities.filterIndexed { i, _ -> i != index } }) { Text("Убрать", color = Muted) }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().hazeSource(hazeState).sky())
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(44.dp)) {
                        Text("Одежда по погоде", color = White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
                        Box(Modifier.align(Alignment.CenterEnd)) {
                            Box(
                                Modifier.size(44.dp).frostedGlass(CircleShape, 1.4f)
                                    .clickable(onClickLabel = "Открыть меню", role = Role.Button) { menuOpen = true }
                                    .semantics { contentDescription = "Меню" },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(Modifier.size(20.dp, 4.dp)) {
                                    listOf(2.dp, 10.dp, 18.dp).forEach { drawCircle(White, 2.dp.toPx(), Offset(it.toPx(), size.height / 2f)) }
                                }
                            }
                            DropdownMenu(
                                expanded = menuOpen, onDismissRequest = { menuOpen = false },
                                shape = RoundedCornerShape(20.dp), containerColor = Color(0xF2222F52),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                            ) {
                                listOf("Профиль комфорта", "План дня").forEach { item ->
                                    DropdownMenuItem(text = { Text(item, color = White) }, onClick = { menuOpen = false; openSheet = item })
                                }
                            }
                        }
                    }
                    Text(weather?.place ?: "Местоположение не определено", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Text(weather?.icon ?: "🌤️", fontSize = 48.sp, modifier = Modifier.padding(top = 16.dp))
                    if (weather == null) {
                        Text(if (loading) "Загружаем прогноз…" else message, color = White, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 16.dp))
                    } else {
                        Text("${weather!!.temperature.roundToInt()}°", color = White, fontSize = 104.sp, fontWeight = FontWeight.Thin, letterSpacing = (-3).sp)
                        Text(weather!!.description, color = White, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                        Text("Ощущается как ${weather!!.feelsLike.roundToInt()}°", color = Muted, fontSize = 14.sp)
                        Row(Modifier.fillMaxWidth().padding(top = 20.dp).frostedGlass(CircleShape).padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Metric("Влажность", "${weather!!.humidity}%")
                            Metric("Ветер", "${weather!!.windKmh.roundToInt()} км/ч")
                            Metric("Осадки", "${weather!!.precipitationChance}%")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    GlassButton(
                        text = if (loading) "Загрузка…" else "Обновить погоду",
                        enabled = !loading,
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (granted) loadWeather() else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                    )
                }

                GlassCard {
                    SectionTitle("Прогноз на 23 часа")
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
                            thumb = { Box(Modifier.size(width = 40.dp, height = 28.dp).liquidGlass(CircleShape, 3f), contentAlignment = Alignment.Center) { Box(Modifier.size(10.dp).background(Sun, CircleShape)) } },
                            track = {
                                val fraction = safeIndex / points.lastIndex.toFloat().coerceAtLeast(1f)
                                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Sun))
                                }
                            }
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
                    SectionTitle("Твои планы")
                    ChoiceGroup("Активность", listOf("Прогулка", "Бег", "Велосипед", "Учёба", "Отдых"), activity) { activity = it }
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Продолжительность выхода", color = Muted, fontSize = 12.sp)
                        val fieldColors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White, focusedContainerColor = Color.White.copy(alpha = 0.12f), unfocusedContainerColor = Color.White.copy(alpha = 0.07f), focusedBorderColor = Color.White.copy(alpha = 0.55f), unfocusedBorderColor = Color.White.copy(alpha = 0.16f))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = durationHoursText, onValueChange = { durationHoursText = it.filter(Char::isDigit).take(2) }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = { Text("ч", color = Muted) }, shape = CircleShape, colors = fieldColors)
                            OutlinedTextField(value = durationMinutesText, onValueChange = { durationMinutesText = it.filter(Char::isDigit).take(2) }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = { Text("мин", color = Muted) }, shape = CircleShape, colors = fieldColors)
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
                Text("Прогноз Open-Meteo · рекомендации ориентируются на выбранное время и весь период выхода.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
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
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(label, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun TemperatureInfo(modifier: Modifier, label: String, value: String, time: String, tint: Color) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = tint, fontSize = 34.sp, fontWeight = FontWeight.Light)
        Text(time, color = White, fontSize = 12.sp)
    }
}

// Переключатель со стеклянной «каплей»: её можно взять и тащить, при подъёме она работает как линза
@Composable
private fun ChoiceGroup(title: String, values: List<String>, selected: String, onSelect: (String) -> Unit) {
    val perRow = if (values.size > 4) 3 else values.size
    val rows = (values.size + perRow - 1) / perRow
    val index = values.indexOf(selected)
    fun cellOf(i: Int) = Offset((i % perRow).toFloat(), (i / perRow).toFloat())

    val position = remember { Animatable(cellOf(index.coerceAtLeast(0)), Offset.VectorConverter) }
    val lift = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(index >= 0) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val currentIndex by rememberUpdatedState(index)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val lens = remember { if (Build.VERSION.SDK_INT >= 33) LiquidLens() else null }

    LaunchedEffect(index, dragging) {
        if (dragging) {
            lift.animateTo(1f, spring(0.6f, 500f))
        } else if (index >= 0) {
            val target = cellOf(index)
            if (!shown) { position.snapTo(target); shown = true }
            if (position.value != target) {
                coroutineScope {
                    launch { lift.animateTo(1f, spring(stiffness = 900f)) }
                    position.animateTo(target, spring(0.72f, 380f))
                }
            }
            lift.animateTo(0f, spring(0.6f, 400f))
        }
    }

    val hover by remember(perRow) {
        derivedStateOf { position.value.y.roundToInt() * perRow + position.value.x.roundToInt() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Muted, fontSize = 13.sp)
        BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp * rows + 8.dp)) {
            val cellWidth = (maxWidth - 8.dp) / perRow

            // Дорожка и подписи: именно этот слой преломляется под каплей
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    if (Build.VERSION.SDK_INT >= 33 && lens != null) {
                        val cw = cellWidth.toPx()
                        val ch = 44.dp.toPx()
                        val grow = 1f + 0.18f * lift.value
                        renderEffect = if (shown && lift.value > 0.01f) lens.effect(
                            center = Offset(4.dp.toPx() + cw * (position.value.x + 0.5f), 4.dp.toPx() + ch * (position.value.y + 0.5f)),
                            halfWidth = cw * grow / 2f,
                            halfHeight = ch * grow / 2f,
                            strength = lift.value.coerceIn(0f, 1f)
                        ) else null
                    }
                }.background(Color.Black.copy(alpha = 0.18f), RoundedCornerShape(26.dp)).padding(4.dp)
            ) {
                values.forEachIndexed { i, value ->
                    val active = shown && i == hover
                    Box(
                        Modifier.offset(x = cellWidth * (i % perRow), y = 44.dp * (i / perRow)).size(cellWidth, 44.dp)
                            .semantics {
                                role = Role.RadioButton
                                this.selected = i == index
                                onClick { currentOnSelect(value); true }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(value, color = if (active) White else Muted, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                    }
                }
            }

            // Капля: в покое матовая, в руке прозрачная, крупнее и с тенью
            if (shown) {
                Box(
                    Modifier.offset { IntOffset((4.dp.toPx() + cellWidth.toPx() * position.value.x).roundToInt(), (4.dp.toPx() + 44.dp.toPx() * position.value.y).roundToInt()) }
                        .size(cellWidth, 44.dp)
                        .graphicsLayer {
                            val stretch = (abs(position.velocity.x) * 0.025f).coerceAtMost(0.2f)
                            scaleX = 1f + 0.18f * lift.value + stretch
                            scaleY = 1f + 0.18f * lift.value - stretch * 0.5f
                            shadowElevation = 14.dp.toPx() * lift.value.coerceAtLeast(0f)
                            shape = CircleShape
                            ambientShadowColor = Color.Black.copy(alpha = 0.4f)
                        }
                        .drawBehind {
                            val rest = 1f - lift.value.coerceIn(0f, 1f)
                            drawRoundRect(Color.White.copy(alpha = 0.03f + 0.18f * rest), cornerRadius = CornerRadius(size.height / 2f))
                        }
                        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.45f))), CircleShape)
                )
            }

            // Жесты: тап выбирает, а за каплю можно схватиться и тащить
            Box(
                Modifier.fillMaxSize().pointerInput(values, cellWidth) {
                    val pad = 4.dp.toPx()
                    val cw = cellWidth.toPx()
                    val ch = 44.dp.toPx()
                    fun indexAt(p: Offset): Int {
                        val column = ((p.x - pad) / cw).toInt().coerceIn(0, perRow - 1)
                        val row = ((p.y - pad) / ch).toInt().coerceIn(0, rows - 1)
                        return (row * perRow + column).coerceAtMost(values.lastIndex)
                    }
                    fun follow(p: Offset) {
                        val target = Offset(
                            ((p.x - pad) / cw - 0.5f).coerceIn(0f, perRow - 1f),
                            ((p.y - pad) / ch - 0.5f).coerceIn(0f, rows - 1f)
                        )
                        scope.launch { position.snapTo(target) }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (currentIndex >= 0 && indexAt(down.position) == currentIndex) {
                            down.consume()
                            dragging = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            var last = down.position
                            var lastCell = currentIndex
                            var finished = false
                            try {
                                finished = drag(down.id) { change ->
                                    change.consume()
                                    last = change.position
                                    follow(last)
                                    val cell = indexAt(last)
                                    if (cell != lastCell) {
                                        lastCell = cell
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            } finally {
                                if (finished) currentOnSelect(values[indexAt(last)])
                                dragging = false
                            }
                        } else {
                            waitForUpOrCancellation()?.let { up ->
                                up.consume()
                                currentOnSelect(values[indexAt(up.position)])
                            }
                        }
                    }
                }
            )
        }
    }
}

// Шейдер линзы (Android 13+): увеличивает и изгибает картинку у краёв капли, с лёгкой радужной каймой
@RequiresApi(33)
private class LiquidLens {
    private val shader = RuntimeShader("""
        uniform shader content;
        uniform float2 center;
        uniform float2 halfSize;
        uniform float strength;

        half4 main(float2 p) {
            float2 d = p - center;
            float r = halfSize.y;
            float2 q = float2(max(abs(d.x) - (halfSize.x - r), 0.0) * sign(d.x), d.y);
            float len = length(q);
            if (len >= r) return content.eval(p);
            float edge = pow(len / r, 4.0);
            float2 n = q / max(len, 0.001);
            float2 base = center + d * (1.0 - 0.14 * strength);
            float2 bend = n * edge * r * 0.45 * strength;
            half4 color = content.eval(base - bend);
            color.r = content.eval(base - bend * 1.18).r;
            color.b = content.eval(base - bend * 0.82).b;
            return color;
        }
    """)

    fun effect(center: Offset, halfWidth: Float, halfHeight: Float, strength: Float): androidx.compose.ui.graphics.RenderEffect {
        shader.setFloatUniform("center", center.x, center.y)
        shader.setFloatUniform("halfSize", halfWidth, halfHeight)
        shader.setFloatUniform("strength", strength)
        return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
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
        SectionTitle("Что надеть: " + activity.lowercase())
        Text("Расчётная температура с учётом профиля: " + temp.roundToInt() + "°", color = Muted, fontSize = 11.sp)
        RecommendationLine("Верхний слой одежды", middle)
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        RecommendationLine("Куртка", jacket)
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        RecommendationLine("Низ и обувь", lower + "; " + shoes)
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        RecommendationLine("Голова и аксессуары", accessories)
        if (selected != null && coldest != null && warmest != null) {
            Text("За выход: " + coldest.feelsLike.roundToInt() + "° в " + coldest.time.format(DateTimeFormatter.ofPattern("HH:mm")) + " — " + warmest.feelsLike.roundToInt() + "° в " + warmest.time.format(DateTimeFormatter.ofPattern("HH:mm")) + ".", color = Muted, fontSize = 11.sp)
            if (warmest.feelsLike - coldest.feelsLike >= 7) Text("Температура заметно изменится: предусмотрена возможность снять или добавить слой.", color = Accent, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RecommendationLine(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = Muted, fontSize = 12.sp)
        Text(detail, color = White, fontSize = 16.sp, lineHeight = 21.sp)
    }
}
