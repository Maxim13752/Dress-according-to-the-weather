package com.maxim.dressweather

import android.Manifest
import android.location.Location
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathOperation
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WeatherWidget.schedule(this)
        PlannedEventReminders.scheduleAll(this)
        setContent { DressWeatherApp() }
    }
}

private val Ink = Color(0xFF101317)
internal val White = Color(0xFFFFFFFF)
internal val Muted = Color(0xB8EBF0FF)
internal val Accent = Color(0xFFA8D8FF)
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
    fallbackTint = HazeTint(Color(0xB32A303A))
)

@Composable
private fun Modifier.frostedGlass(shape: Shape, strength: Float = 1f): Modifier =
    clip(shape).hazeEffect(state = LocalHaze.current, style = FrostStyle).liquidGlass(shape, strength)

@Composable
internal fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(32.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, color = White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp)
}

@Composable
private fun GlassButton(text: String, onClick: () -> Unit, enabled: Boolean = true, frosted: Boolean = true) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).jelly(enabled, onClick).then(if (frosted) Modifier.frostedGlass(CircleShape, 1.4f) else Modifier.liquidGlass(CircleShape, 1.4f)).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (enabled) White else Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

// Спокойный графитовый фон с мягким рассеянным светом, чтобы стеклу было что размывать
private fun Modifier.sky(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF39424F), Color(0xFF20262F), Ink)))
    fun light(alpha: Float, x: Float, y: Float, r: Float) {
        val center = Offset(size.width * x, size.height * y)
        val radius = size.width * r
        drawCircle(Brush.radialGradient(listOf(Color(0xFFC9D6E8).copy(alpha = alpha), Color.Transparent), center, radius), radius, center)
    }
    light(0.22f, 0.85f, 0.04f, 0.95f)
    light(0.11f, 0.0f, 0.45f, 0.90f)
    light(0.09f, 1.0f, 0.80f, 0.85f)
}

// Значок погоды из «жидкого стекла», нарисованный кодом
@Composable
private fun GlassWeatherIcon(icon: String, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawWeatherIcon(icon) }
}

internal fun DrawScope.drawWeatherIcon(icon: String) {
        val u = size.minDimension / 100f
        fun glass(path: Path, tint: Color) {
            val b = path.getBounds()
            drawPath(path, Brush.linearGradient(listOf(tint.copy(alpha = 0.85f), tint.copy(alpha = 0.28f)), b.topLeft, b.bottomRight))
            drawPath(path, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.1f), Color.White.copy(alpha = 0.6f)), b.topLeft, b.bottomRight), style = Stroke(1.3f * u))
        }
        fun oval(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(Offset(x * u, y * u), r * u)) }
        fun sun(x: Float, y: Float, r: Float) {
            val center = Offset(x * u, y * u)
            drawCircle(Brush.radialGradient(listOf(Sun.copy(alpha = 0.45f), Color.Transparent), center, r * 1.8f * u), r * 1.8f * u, center)
            glass(oval(x, y, r), Sun)
            drawOval(Color.White.copy(alpha = 0.55f), Offset((x - r * 0.62f) * u, (y - r * 0.72f) * u), Size(r * 0.7f * u, r * 0.38f * u))
        }
        fun cloud(dy: Float) {
            var path = Path().apply { addRoundRect(RoundRect(14f * u, (48f + dy) * u, 86f * u, (76f + dy) * u, CornerRadius(14f * u))) }
            path = Path.combine(PathOperation.Union, path, oval(38f, 50f + dy, 17f))
            path = Path.combine(PathOperation.Union, path, oval(59f, 46f + dy, 21f))
            glass(path, Color(0xFFDCE6F5))
        }
        fun drop(x: Float, y: Float) = glass(Path().apply {
            moveTo((x + 2f) * u, y * u)
            cubicTo((x + 2f) * u, (y + 6f) * u, (x + 6f) * u, (y + 14f) * u, (x - 1f) * u, (y + 15f) * u)
            cubicTo((x - 7f) * u, (y + 14f) * u, (x - 3f) * u, (y + 7f) * u, (x + 2f) * u, y * u)
            close()
        }, Color(0xFF8CC8FF))

        when (icon) {
            "☀️" -> sun(50f, 50f, 27f)
            "🌤️" -> { sun(64f, 34f, 21f); cloud(6f) }
            "☁️" -> cloud(0f)
            "🌫️" -> {
                cloud(-14f)
                listOf(68f, 80f).forEachIndexed { i, y ->
                    glass(Path().apply { addRoundRect(RoundRect((16f + i * 10f) * u, y * u, (74f + i * 10f) * u, (y + 7f) * u, CornerRadius(4f * u))) }, Color(0xFFDCE6F5))
                }
            }
            "🌧️" -> { cloud(-12f); drop(34f, 69f); drop(52f, 76f); drop(70f, 69f) }
            "❄️" -> { cloud(-12f); listOf(Offset(32f, 74f), Offset(50f, 85f), Offset(68f, 74f)).forEach { glass(oval(it.x, it.y, 5f), Color.White) } }
            "⛈️" -> {
                cloud(-12f)
                glass(Path().apply {
                    moveTo(52f * u, 60f * u); lineTo(39f * u, 80f * u); lineTo(49f * u, 80f * u)
                    lineTo(44f * u, 97f * u); lineTo(64f * u, 73f * u); lineTo(53f * u, 73f * u)
                    lineTo(59f * u, 60f * u); close()
                }, Sun)
            }
            else -> { sun(66f, 34f, 16f); cloud(6f) }
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DressWeatherApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activity by remember { mutableStateOf("Прогулка") }
    var bias by remember(activity) { mutableStateOf(context.widgetPrefs().getFloat("bias_$activity", 0f)) }
    var intensity by remember { mutableStateOf("Умеренная") }
    var outingStartText by remember { mutableStateOf("") }
    var outingEndText by remember { mutableStateOf("") }
    var ageGroup by remember { mutableStateOf(context.widgetPrefs().getString("age", "Не выбрано")!!) }
    var coldSensitivity by remember { mutableStateOf(context.widgetPrefs().getString("cold", "Обычно")!!) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var openSheet by remember { mutableStateOf<String?>(null) }
    var plannedActivities by remember { mutableStateOf(PlannedEventStore.load(context)) }
    var planTomorrow by remember { mutableStateOf(false) }
    var showAddPlanDialog by remember { mutableStateOf(false) }
    var planTitle by remember { mutableStateOf("") }
    var planStartText by remember { mutableStateOf("09:00") }
    var planEndText by remember { mutableStateOf("10:00") }
    var planNotifyBefore by remember { mutableStateOf(false) }
    var planMessage by remember { mutableStateOf<String?>(null) }
    var feedbackStatus by remember { mutableStateOf<String?>(null) }
    var weather by remember { mutableStateOf(ForecastCache.load(context)?.first) }
    var savedAt by remember { mutableStateOf(ForecastCache.load(context)?.second) }
    var cityQuery by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(Favorites.load(context)) }
    var noCoat by remember { mutableStateOf(context.widgetPrefs().getBoolean("noCoat", false)) }
    var noHat by remember { mutableStateOf(context.widgetPrefs().getBoolean("noHat", false)) }
    var morning by remember { mutableStateOf(context.widgetPrefs().getBoolean("morning", false)) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        morning = ok
        MorningWorker.set(context, ok)
    }
    val planNotifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        planNotifyBefore = ok
        if (!ok) planMessage = "Разрешение на уведомления не выдано — напоминание не включено."
    }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Разреши геолокацию, чтобы загрузить почасовой прогноз.") }

    fun fetch(location: Location) {
        loading = true
        scope.launch {
            try {
                val data = WeatherRepository.load(location)
                val fresh = data.copy(place = Places.name(context, location) ?: data.place)
                weather = fresh
                savedAt = null
                selectedIndex = 0
                context.widgetPrefs().edit().putString("lat", location.latitude.toString()).putString("lon", location.longitude.toString()).apply()
                ForecastCache.save(context, fresh)
                WeatherWidget.show(context, fresh)
                message = ""
            } catch (_: Exception) {
                message = "Не удалось получить прогноз. Проверь подключение к интернету."
                ForecastCache.load(context)?.let { weather = it.first; savedAt = it.second }
            } finally { loading = false }
        }
    }

    fun loadWeather() {
        val prefs = context.widgetPrefs()
        if (prefs.getBoolean("manual", false)) {
            fetch(Location("manual").apply {
                latitude = prefs.getString("lat", "0")!!.toDouble()
                longitude = prefs.getString("lon", "0")!!.toDouble()
            })
            return
        }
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
        fetch(location)
    }

    LaunchedEffect(ageGroup, coldSensitivity) {
        context.widgetPrefs().edit().putString("age", ageGroup).putString("cold", coldSensitivity).apply()
        WeatherWidget.refreshNow(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) loadWeather() else message = "Без разрешения на геолокацию прогноз недоступен."
    }

    val points = weather?.hours.orEmpty()
    val safeIndex = selectedIndex.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val selected = points.getOrNull(safeIndex)
    val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    val automaticOuting = outingStartText.isBlank() && outingEndText.isBlank()
    val outingStart = if (automaticOuting || outingStartText.isBlank()) points.firstOrNull()?.time
        else runCatching { LocalTime.parse(outingStartText, timeFormat) }.getOrNull()?.let { time ->
            points.firstOrNull()?.time?.toLocalDate()?.atTime(time)?.let { candidate ->
                if (points.firstOrNull()?.time?.let { candidate.isBefore(it.minusMinutes(30)) } == true) candidate.plusDays(1) else candidate
            }
        }
    val outingEnd = if (automaticOuting) outingStart?.plusHours(2)
        else runCatching { LocalTime.parse(outingEndText, timeFormat) }.getOrNull()?.let { time ->
            outingStart?.toLocalDate()?.atTime(time)?.let { candidate -> if (!candidate.isAfter(outingStart)) candidate.plusDays(1) else candidate }
        } ?: outingStart?.plusHours(2)
    val outing = if (outingStart != null && outingEnd != null && !outingEnd.isBefore(outingStart)) {
        points.filter { !it.time.isBefore(outingStart) && !it.time.isAfter(outingEnd) }
            .ifEmpty { listOfNotNull(points.minByOrNull { kotlin.math.abs(java.time.Duration.between(it.time, outingStart).toMinutes()) }) }
    } else emptyList()
    val outingSelected = outing.firstOrNull() ?: selected
    val coldest = outing.minByOrNull { it.feelsLike }
    val warmest = outing.maxByOrNull { it.feelsLike }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Ink, surface = Color(0xFF232830))) {
        val hazeState = remember { HazeState() }
        CompositionLocalProvider(LocalHaze provides hazeState) {
        openSheet?.let { sheet ->
            ModalBottomSheet(
                onDismissRequest = { openSheet = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                containerColor = Color(0xFF252B34)
            ) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionTitle(if (sheet == "Мои планы") "Мои планы" else sheet)
                    if (sheet == "Город") {
                        OutlinedTextField(value = cityQuery, onValueChange = { cityQuery = it }, singleLine = true, shape = CircleShape, placeholder = { Text("Название города") }, modifier = Modifier.fillMaxWidth())
                        GlassButton(text = "Показать погоду", frosted = false, onClick = {
                            scope.launch {
                                val found = Places.find(context, cityQuery)
                                if (found == null) message = "Город не найден" else {
                                    context.widgetPrefs().edit().putBoolean("manual", true).apply()
                                    openSheet = null
                                    fetch(found)
                                }
                            }
                        })
                        if (message.isNotEmpty()) Text(message, color = Muted, fontSize = 13.sp)
                        JellyTextButton(onClick = {
                            val p = context.widgetPrefs()
                            val w = weather
                            if (w != null && p.contains("lat")) {
                                favorites = favorites.filter { it.name != w.place } + Favorite(w.place, p.getString("lat", "0")!!.toDouble(), p.getString("lon", "0")!!.toDouble())
                                Favorites.save(context, favorites)
                            }
                        }) { Text("Добавить текущее место в избранное", color = Accent) }
                        favorites.forEach { place ->
                            Row(Modifier.fillMaxWidth()) {
                                JellyTextButton(modifier = Modifier.weight(1f), onClick = {
                                    context.widgetPrefs().edit().putBoolean("manual", true).apply()
                                    openSheet = null
                                    fetch(place.location())
                                }) { Text(place.name, color = White) }
                                JellyTextButton(onClick = { favorites = favorites - place; Favorites.save(context, favorites) }) { Text("Убрать", color = Muted) }
                            }
                        }
                        JellyTextButton(onClick = {
                            context.widgetPrefs().edit().putBoolean("manual", false).apply()
                            openSheet = null
                            loadWeather()
                        }) { Text("Вернуться к моему местоположению", color = Accent) }
                    } else if (sheet == "Профиль комфорта") {
                        Text("Возраст и привычная чувствительность к холоду уточняют рекомендации.", color = Muted, fontSize = 13.sp)
                        ChoiceGroup("Возраст", listOf("До 12", "13–17", "18–64", "65+"), ageGroup) { ageGroup = it }
                        ChoiceGroup("Как обычно переносишь холод?", listOf("Мёрзну", "Обычно", "Не мёрзну"), coldSensitivity) { coldSensitivity = it }
                        listOf("У меня нет пуховика", "Не ношу шапки", "Уведомление в 07:30").forEachIndexed { i, label ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, color = White, modifier = Modifier.weight(1f))
                                Switch(checked = listOf(noCoat, noHat, morning)[i], onCheckedChange = { on ->
                                    when (i) {
                                        0 -> { noCoat = on; context.widgetPrefs().edit().putBoolean("noCoat", on).apply() }
                                        1 -> { noHat = on; context.widgetPrefs().edit().putBoolean("noHat", on).apply() }
                                        else -> if (on && Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            else { morning = on; MorningWorker.set(context, on) }
                                    }
                                })
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                        Text("Обратная связь по рекомендациям", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Отметь, насколько комфортным оказался подобранный комплект. Поправка сохранится для выбранной активности.", color = Muted, fontSize = 12.sp)
                        GlassButton(text = "Замёрз", onClick = {
                            bias = (bias + 1f).coerceIn(-5f, 5f)
                            context.widgetPrefs().edit().putFloat("bias_$activity", bias).apply()
                            feedbackStatus = if (bias >= 5f) "Поправка достигла максимума: +5°" else "Поправка для выбранной активности: " + (if (bias > 0) "+" else "") + bias.roundToInt() + "°"
                            WeatherWidget.refreshNow(context)
                        })
                        GlassButton(text = "Вспотел", onClick = {
                            bias = (bias - 1f).coerceIn(-5f, 5f)
                            context.widgetPrefs().edit().putFloat("bias_$activity", bias).apply()
                            feedbackStatus = if (bias <= -5f) "Поправка достигла минимума: −5°" else "Поправка для выбранной активности: " + (if (bias > 0) "+" else "") + bias.roundToInt() + "°"
                            WeatherWidget.refreshNow(context)
                        })
                        GlassButton(text = "Сбросить поправку", onClick = {
                            bias = 0f
                            feedbackStatus = "Поправка сброшена"
                            context.widgetPrefs().edit().putFloat("bias_$activity", bias).apply()
                            WeatherWidget.refreshNow(context)
                        })
                        feedbackStatus?.let { Text(it, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                        Text(if (bias == 0f) "Поправки пока нет · ${activity.lowercase()}" else "Текущая поправка для «${activity.lowercase()}»: ${bias.roundToInt()}°", color = Muted, fontSize = 12.sp)
                    } else {
                        Text("Добавляй занятия с точным временем начала и окончания. Пересечения приложение предупредит заранее.", color = Muted, fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (planTomorrow) "Дата: завтра" else "Дата: сегодня", color = White, modifier = Modifier.weight(1f))
                            Switch(checked = planTomorrow, onCheckedChange = { planTomorrow = it; planMessage = null })
                        }
                        GlassButton(text = "＋  Добавить занятие", onClick = {
                            planTitle = ""
                            planStartText = "09:00"
                            planEndText = "10:00"
                            planNotifyBefore = false
                            showAddPlanDialog = true
                        })
                        planMessage?.let { Text(it, color = if (it.startsWith("Пересечение") || it.startsWith("Не удалось")) Color(0xFFFFC58A) else Accent, fontSize = 12.sp) }
                        if (plannedActivities.isEmpty()) {
                            Text("Пока нет запланированных занятий. Добавь первое — приложение подберёт одежду по прогнозу.", color = Muted, fontSize = 13.sp)
                        }
                        plannedActivities.forEachIndexed { index, item ->
                            val forecastHours = points.filter {
                                !it.time.isBefore(item.startDateTime.withMinute(0).withSecond(0).withNano(0)) &&
                                    it.time.isBefore(item.endDateTime.plusHours(1))
                            }
                            val covered = points.isNotEmpty() &&
                                !points.first().time.isAfter(item.startDateTime) &&
                                !points.last().time.isBefore(item.endDateTime)
                            val coldestHour = forecastHours.minByOrNull { it.feelsLike }
                            val outfit = coldestHour?.let {
                                WeatherWidget.shortOutfit(adjustedTemp(it.feelsLike, ageGroup, coldSensitivity) - bias)
                            }
                            Column(
                                Modifier.fillMaxWidth().frostedGlass(RoundedCornerShape(24.dp), 1.1f).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(item.title, color = White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${item.date.format(DateTimeFormatter.ofPattern("dd.MM"))} · ${item.start.format(timeFormat)}–${item.endDateTime.format(timeFormat)}" +
                                                (if (item.endDateTime.toLocalDate() != item.date) " (+1 день)" else ""),
                                            color = Muted, fontSize = 12.sp
                                        )
                                    }
                                    Box(
                                        Modifier.size(width = 76.dp, height = 38.dp)
                                            .frostedGlass(RoundedCornerShape(14.dp), 1.35f)
                                            .clickable {
                                                PlannedEventReminders.cancel(context, item)
                                                plannedActivities = plannedActivities.filterIndexed { i, _ -> i != index }
                                                PlannedEventStore.save(context, plannedActivities)
                                                planMessage = "Занятие удалено"
                                            },
                                        contentAlignment = Alignment.Center
                                    ) { Text("Убрать", color = White, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                                }
                                if (item.notifyBefore) {
                                    Text("🔔 Напоминание за 10 минут включено", color = Accent, fontSize = 11.sp)
                                }
                                HorizontalDivider(color = White.copy(alpha = 0.12f))
                                if (covered && coldestHour != null && outfit != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${coldestHour.feelsLike.roundToInt()}°", color = White, fontSize = 27.sp, fontWeight = FontWeight.Light)
                                        Text("  ·  прохладнейший час занятия", color = Muted, fontSize = 11.sp)
                                    }
                                    Text("Что надеть", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(outfit, color = White, fontSize = 14.sp)
                                    val rain = forecastHours.any { it.code in 51..67 || it.code in 80..82 || it.precipitationChance >= 45 }
                                    val wind = forecastHours.maxOfOrNull { it.windKmh } ?: 0.0
                                    if (rain) Text("Возможны осадки — пригодится защита от дождя.", color = Muted, fontSize = 12.sp)
                                    if (wind >= 25) Text("Ветер до ${wind.roundToInt()} км/ч — лучше выбрать непродуваемый верхний слой.", color = Muted, fontSize = 12.sp)
                                } else {
                                    Text("Для этого времени пока нет полного прогноза. Одежду рассчитать не получится.", color = Color(0xFFFFC58A), fontSize = 12.sp)
                                }
                            }
                        }
                        if (showAddPlanDialog) {
                            AlertDialog(
                                onDismissRequest = { showAddPlanDialog = false },
                                containerColor = Color(0xFF252B34),
                                title = { Text("Новое занятие", color = White, fontWeight = FontWeight.SemiBold) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        OutlinedTextField(
                                            value = planTitle,
                                            onValueChange = { planTitle = it },
                                            singleLine = true,
                                            label = { Text("Что планируешь?") },
                                            placeholder = { Text("Например, прогулка") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(if (planTomorrow) "Завтра" else "Сегодня", color = White, modifier = Modifier.weight(1f))
                                            Switch(checked = planTomorrow, onCheckedChange = { planTomorrow = it })
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = planStartText, onValueChange = { planStartText = it },
                                                modifier = Modifier.weight(1f), singleLine = true,
                                                label = { Text("С") }, placeholder = { Text("09:00") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                                            )
                                            OutlinedTextField(
                                                value = planEndText, onValueChange = { planEndText = it },
                                                modifier = Modifier.weight(1f), singleLine = true,
                                                label = { Text("До") }, placeholder = { Text("10:00") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                                            )
                                        }
                                        Text("Формат времени: ЧЧ:ММ. Если окончание раньше начала, занятие считается переходящим на следующий день.", color = Muted, fontSize = 11.sp)
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("Присылать уведомление о событии", color = White, fontSize = 13.sp)
                                                Text("За 10 минут до начала · с советом по одежде", color = Muted, fontSize = 11.sp)
                                            }
                                            Switch(
                                                checked = planNotifyBefore,
                                                onCheckedChange = { enabled ->
                                                    if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                                    ) planNotifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    else planNotifyBefore = enabled
                                                }
                                            )
                                        }
                                    }
                                },
                                confirmButton = {
                                    JellyTextButton(onClick = {
                                        val startTime = runCatching { LocalTime.parse(planStartText.trim(), timeFormat) }.getOrNull()
                                        val endTime = runCatching { LocalTime.parse(planEndText.trim(), timeFormat) }.getOrNull()
                                        if (planTitle.isBlank() || startTime == null || endTime == null || startTime == endTime) {
                                            planMessage = "Укажи название и корректное время в формате ЧЧ:ММ."
                                        } else {
                                            val date = LocalDate.now().plusDays(if (planTomorrow) 1 else 0)
                                            val endDateTime = date.atTime(endTime).let { if (!it.isAfter(date.atTime(startTime))) it.plusDays(1) else it }
                                            val minutes = java.time.Duration.between(date.atTime(startTime), endDateTime).toMinutes().toInt()
                                            val event = PlannedEvent(planTitle.trim(), date, startTime, minutes, planNotifyBefore)
                                            val conflict = plannedActivities.firstOrNull { it.overlaps(event) }
                                            if (conflict != null) {
                                                planMessage = "Пересечение с занятием: " + conflict.display()
                                            } else {
                                                plannedActivities = (plannedActivities + event).sortedWith(compareBy<PlannedEvent> { it.date }.thenBy { it.start })
                                                PlannedEventStore.save(context, plannedActivities)
                                                PlannedEventReminders.schedule(context, event)
                                                planMessage = if (event.notifyBefore) "Занятие добавлено — напоминание включено" else "Занятие добавлено"
                                                showAddPlanDialog = false
                                            }
                                        }
                                    }) { Text("Сохранить", color = Accent) }
                                },
                                dismissButton = {
                                    JellyTextButton(onClick = { showAddPlanDialog = false }) { Text("Отмена", color = Muted) }
                                }
                            )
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
                                Modifier.size(44.dp).jelly { menuOpen = true }.frostedGlass(CircleShape, 1.4f)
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
                                shape = RoundedCornerShape(22.dp), containerColor = Color(0xEB2E3541),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                            ) {
                                listOf("Город", "Профиль комфорта", "Мои планы").forEach { item ->
                                    DropdownMenuItem(text = { Text(item, color = White) }, onClick = { menuOpen = false; openSheet = item })
                                }
                            }
                        }
                    }
                    Text(weather?.place ?: "Местоположение не определено", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    GlassWeatherIcon(weather?.icon ?: "🌤️", Modifier.padding(top = 12.dp).size(132.dp))
                    if (weather == null) {
                        Text(if (loading) "Загружаем прогноз…" else message, color = White, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 16.dp))
                    } else {
                        Box {
                            Text("${weather!!.temperature.roundToInt()}", color = White, fontSize = 104.sp, fontWeight = FontWeight.Light)
                            Text("°", color = White, fontSize = 104.sp, fontWeight = FontWeight.Light, softWrap = false,
                                modifier = Modifier.align(Alignment.TopEnd).layout { m, c ->
                                    val t = m.measure(c.copy(minWidth = 0, maxWidth = 1000))
                                    layout(0, t.height) { t.place(0, 0) }
                                })
                        }
                        if (savedAt != null) {
                            val age = ForecastCache.ageMinutes(context)
                            val freshness = when {
                                age == null -> "Сохранённый прогноз · время обновления неизвестно"
                                age < 60 -> "Сохранённый прогноз · обновлён " + age + " мин назад"
                                age < 1440 -> "Данные могут устареть · " + (age / 60) + " ч назад"
                                else -> "Устаревший прогноз · " + (age / 1440) + " дн. назад"
                            }
                            Text(freshness, color = if (age != null && age < 60) Accent else Muted, fontSize = 12.sp)
                        }
                        if (message.contains("Не удалось") && weather != null) {
                            Text("Нет связи с Open-Meteo. Показываем последний сохранённый прогноз; погода могла измениться.", color = Color(0xFFFFC58A), fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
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
                            Text("${selected.time.format(timeFormat)}", color = Sun, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Влажность ${selected.humidity}%  ·  ветер ${selected.windKmh.roundToInt()} км/ч", color = Muted, fontSize = 10.sp)
                        }
                        Text("Цвет линии: синий — холоднее, красный — теплее.", color = Muted, fontSize = 10.sp)
                    } else {
                        Text("Загрузи прогноз, чтобы увидеть температуру по часам.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
                    }
                }

                GlassCard {
                    SectionTitle("Подбор одежды")
                    Text("Укажи время выхода и возвращения — приложение подберёт одежду по погоде за весь период.", color = Muted, fontSize = 12.sp)
                    ChoiceGroup("Активность", listOf("Прогулка", "Бег", "Велосипед", "Учёба", "Отдых"), activity) { activity = it }
                    val fieldColors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White, focusedContainerColor = Color.White.copy(alpha = 0.12f), unfocusedContainerColor = Color.White.copy(alpha = 0.07f), focusedBorderColor = Color.White.copy(alpha = 0.55f), unfocusedBorderColor = Color.White.copy(alpha = 0.16f))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = outingStartText, onValueChange = { outingStartText = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("Сейчас", color = Muted) }, label = { Text("Время выхода") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(18.dp), colors = fieldColors)
                        OutlinedTextField(value = outingEndText, onValueChange = { outingEndText = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("Через 2 часа", color = Muted) }, label = { Text("Возвращение") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(18.dp), colors = fieldColors)
                    }
                    Text(if (automaticOuting) "Автоматически выбран ближайший период на 2 часа." else "Формат времени: ЧЧ:ММ. Можно указать период через полночь.", color = Muted, fontSize = 10.sp)
                    ChoiceGroup("Интенсивность", listOf("Лёгкая", "Умеренная", "Высокая"), intensity) { intensity = it }
                    if (selected != null && coldest != null && warmest != null) {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            if (coldest.feelsLike.roundToInt() == warmest.feelsLike.roundToInt()) TemperatureInfo(Modifier.weight(1f), "Весь период", "${coldest.feelsLike.roundToInt()}°", "без заметных перепадов", White) else {
                            TemperatureInfo(Modifier.weight(1f), "Самое холодное", "${coldest.feelsLike.roundToInt()}°", coldest.time.format(timeFormat), Color(0xFF8DC9F5))
                            TemperatureInfo(Modifier.weight(1f), "Самое тёплое", "${warmest.feelsLike.roundToInt()}°", warmest.time.format(timeFormat), Color(0xFFFFA18F))
                            }
                        }
                    }
                }

                OutfitRecommendation(activity, intensity, outingSelected, coldest, warmest, ageGroup, coldSensitivity, bias, noCoat, noHat)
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
private fun OutfitRecommendation(activity: String, intensity: String, selected: HourForecast?, coldest: HourForecast?, warmest: HourForecast?, ageGroup: String, coldSensitivity: String, bias: Float, noCoat: Boolean, noHat: Boolean) {
    val rawTemp = coldest?.feelsLike ?: selected?.feelsLike ?: 12.0
    val temp = adjustedTemp(rawTemp, ageGroup, coldSensitivity) - bias
    val wind = coldest?.windKmh ?: selected?.windKmh ?: 0.0
    val rain = coldest?.precipitationChance ?: selected?.precipitationChance ?: 0
    val sport = activity == "Бег" || activity == "Велосипед"
    val active = sport && intensity == "Высокая"
    val longOrCold = coldest != null && warmest != null && coldest.time != warmest.time

    // Температурные ступени намеренно узкие: около нуля и при небольшом морозе
    // не предлагаем автоматически полноценную зимнюю экипировку.
    val top = when {
        temp >= 35 -> "Очень лёгкая дышащая одежда; избегай перегрева"
        temp >= 30 -> "Лёгкая футболка из дышащей ткани"
        temp >= 25 -> "Футболка или тонкий топ"
        temp >= 20 -> "Футболка"
        temp >= 15 -> "Футболка или лонгслив"
        temp >= 10 -> "Лонгслив или тонкая кофта"
        temp >= 5 -> "Свитшот или лёгкий джемпер"
        temp >= 0 -> "Кофта или джемпер"
        temp > -5 -> "Обычный свитер или худи"
        temp > -10 -> "Худи или тёплый свитер"
        temp > -15 -> "Тёплый средний слой; термобельё не обязательно"
        temp > -20 -> "Плотный утепляющий слой под зимнюю куртку"
        temp > -25 -> "Тёплый слой и дополнительное утепление"
        temp > -30 -> "Несколько утепляющих слоёв, включая базовый"
        else -> "Многослойная морозозащитная одежда; сократи время на улице"
    }
    val jacket = when {
        temp >= 25 -> if (wind >= 30 || rain >= 55) "Лёгкая ветро- или влагозащитная куртка по погоде" else "Без куртки"
        temp >= 20 -> if (wind >= 30 || rain >= 55) "Тонкая ветровка или дождевик" else "Без куртки или лёгкая ветровка"
        temp >= 15 -> "Лёгкая куртка или ветровка"
        temp >= 10 -> "Лёгкая весенняя куртка"
        temp >= 5 -> "Демисезонная куртка"
        temp >= 0 -> "Плотная демисезонная куртка"
        temp > -5 -> "Утеплённая демисезонная куртка"
        temp > -10 -> if (wind >= 25) "Утеплённая демисезонная куртка с защитой от ветра" else "Хорошая демисезонная куртка"
        temp > -15 -> "Тёплая зимняя куртка"
        temp > -20 -> "Зимняя куртка с хорошим утеплением"
        temp > -25 -> "Очень тёплая зимняя куртка, закрывающая от ветра"
        temp > -30 -> "Экстремально тёплая зимняя одежда"
        else -> "Специализированная морозозащитная одежда; по возможности не выходи надолго"
    }
    val hat = when {
        temp <= -20 -> "Тёплая шапка, закрывающая уши"
        temp <= -10 -> "Тёплая шапка"
        temp <= -5 && wind >= 25 -> "Шапка или тёплый капюшон из-за ветра"
        temp <= 0 && wind >= 35 -> "Лёгкая шапка или капюшон от сильного ветра"
        temp <= -15 && longOrCold -> "Шапка, закрывающая уши"
        else -> "Шапка обычно не нужна"
    }
    val gloves = when {
        temp <= -15 -> "Тёплые перчатки или варежки"
        temp <= -8 -> "Перчатки"
        temp <= 0 && wind >= 25 -> "Перчатки по ветру"
        else -> "Перчатки обычно не нужны"
    }
    val lower = when {
        temp <= -25 -> "Утеплённые зимние брюки; дополнительный слой"
        temp <= -15 -> "Тёплые зимние брюки"
        temp <= -10 -> "Плотные брюки; при долгом выходе дополнительный слой"
        temp <= -5 -> "Плотные джинсы или брюки"
        temp <= 5 -> "Обычные плотные брюки"
        temp <= 15 -> "Джинсы или обычные брюки"
        temp <= 24 -> "Лёгкие брюки"
        else -> "Лёгкие брюки или шорты по комфорту"
    }
    val shoes = when {
        temp <= -15 -> "Утеплённая зимняя обувь с нескользящей подошвой"
        temp <= -5 -> "Закрытая обувь с тёплой подошвой"
        rain >= 55 -> "Закрытая влагозащитная обувь"
        temp <= 5 -> "Закрытая обувь по сезону"
        else -> "Лёгкая обувь по сезону"
    }
    val accessories = if (temp >= 30) "Вода и защита от солнца" else hat + "; " + gloves + "; шарф при сильном ветре"
    val middle = if (active && temp > -15) "Для высокой активности выбери слой легче, чтобы не перегреться" else top
    val coldWarning = temp <= -25
    GlassCard {
        SectionTitle("Что надеть: " + activity.lowercase())
        Text("Расчётная температура с учётом профиля: " + temp.roundToInt() + "°", color = Muted, fontSize = 11.sp)
        RecommendationLine("Верхний слой одежды", middle)
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        RecommendationLine("Куртка", if (noCoat && jacket.contains("куртк", ignoreCase = true)) "Выбери самую тёплую имеющуюся верхнюю одежду и добавь слой под неё" else jacket)
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        RecommendationLine("Низ и обувь", lower + "; " + shoes)
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        RecommendationLine("Голова и аксессуары", if (noHat && hat != "Шапка обычно не нужна") accessories.replace(hat, "Капюшон вместо шапки") else accessories)
        if (coldWarning) Text("При таком морозе особенно важно сократить время на улице и закрыть открытые участки кожи.", color = Accent, fontSize = 12.sp)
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

// Поправка температуры на профиль комфорта (общая для приложения и виджета)
internal fun adjustedTemp(raw: Double, ageGroup: String, coldSensitivity: String): Double {
    val ageCaution = if (ageGroup == "До 12" || ageGroup == "65+") 2.0 else 0.0
    val sensitivity = when (coldSensitivity) { "Мёрзну" -> 3.0; "Не мёрзну" -> -1.5; else -> 0.0 }
    return raw - ageCaution - sensitivity
}
