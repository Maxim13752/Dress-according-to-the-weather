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
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DressWeatherApp() }
    }
}

private val Ink = Color(0xFF0B1220)
private val Panel = Color(0xFF20364C)
private val Accent = Color(0xFF9CE4D2)
private val Muted = Color(0xFFA8B6C8)
private val White = Color(0xFFF5F8FC)
private val Sun = Color(0xFFFFC96B)

@Composable
private fun DressWeatherApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activity by remember { mutableStateOf("Прогулка") }
    var duration by remember { mutableStateOf("60 мин") }
    var intensity by remember { mutableStateOf("Умеренная") }
    var timeOffset by remember { mutableIntStateOf(0) }
    var durationText by remember { mutableStateOf("120") }
    var showPlanner by remember { mutableStateOf(false) }
    var plannedActivities by remember { mutableStateOf(listOf<String>()) }
    var weather by remember { mutableStateOf<WeatherData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Разреши геолокацию и загрузи актуальный прогноз.") }

    fun loadWeather() {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!allowed) {
            message = "Нужно разрешить доступ к местоположению."
            return
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = try {
            manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        } catch (_: SecurityException) { null }
        if (location == null) {
            message = "Координаты пока недоступны. Включи геолокацию и попробуй снова."
            return
        }
        loading = true
        message = ""
        val offset = timeOffset
        scope.launch {
            try {
                weather = WeatherRepository.load(location, offset, durationText.toIntOrNull()?.coerceIn(15, 1440) ?: 120)
            } catch (_: Exception) {
                message = "Не удалось получить прогноз. Проверь подключение к интернету."
            } finally {
                loading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) loadWeather()
        else message = "Без разрешения на геолокацию прогноз недоступен."
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Ink, surface = Panel)) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            Column(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF1D3850), Ink)))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(17.dp)
            ) {
                Text("DRESS WEATHER", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Одежда по погоде", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Актуальный прогноз и комплект под твои планы", color = Muted, fontSize = 13.sp)

                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(25.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("ПОГОДА", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(weather?.place ?: "Местоположение не определено", color = Muted, fontSize = 11.sp)
                            }
                            Text(weather?.icon ?: "🌦️", fontSize = 32.sp)
                        }
                        if (weather == null) {
                            Text(if (loading) "Загружаем прогноз…" else message, color = Muted, fontSize = 13.sp)
                        } else {
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${weather!!.temperature.toInt()}°", color = White, fontSize = 60.sp, fontWeight = FontWeight.Light)
                                Column(Modifier.padding(bottom = 8.dp)) {
                                    Text(weather!!.description, color = White, fontWeight = FontWeight.SemiBold)
                                    Text("Ощущается как ${weather!!.feelsLike.toInt()}°", color = Muted, fontSize = 12.sp)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Metric("Влажность", "${weather!!.humidity}%")
                                Metric("Ветер", "${weather!!.windKmh.toInt()} км/ч")
                                Metric("Осадки", "${weather!!.precipitationChance}%")
                            }
                        }
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (granted) loadWeather()
                                else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                            },
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(if (loading) "Загрузка…" else "⌖  Определить погоду") }
                    }
                }

                Text("Твои планы", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                ChoiceGroup("Активность", listOf("Прогулка", "Бег", "Велосипед", "Учёба", "Отдых"), activity) { activity = it }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Продолжительность выхода", color = Muted, fontSize = 12.sp)
                    OutlinedTextField(value = durationText, onValueChange = { durationText = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        suffix = { Text("мин", color = Muted) }, shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                            focusedBorderColor = Accent, unfocusedBorderColor = White.copy(alpha = 0.18f)))
                }
                ChoiceGroup("Интенсивность", listOf("Лёгкая", "Умеренная", "Высокая"), intensity) { intensity = it }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Время выхода · через " + timeOffset + " ч", color = Muted, fontSize = 12.sp)
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val markerX = (maxWidth - 25.dp) * (timeOffset / 23f)
                        Text("☀", modifier = Modifier.offset(x = markerX), color = Sun, fontSize = 21.sp)
                        Spacer(Modifier.height(22.dp))
                        Slider(value = timeOffset.toFloat(), onValueChange = { timeOffset = it.toInt() },
                            onValueChangeFinished = { if (weather != null) loadWeather() },
                            valueRange = 0f..23f, steps = 22,
                            colors = SliderDefaults.colors(thumbColor = Sun, activeTrackColor = Sun))
                    }
                }

                OutfitRecommendation(activity, intensity, weather)
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("План дня", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showPlanner = !showPlanner }) { Text(if (showPlanner) "Скрыть" else "Открыть") }
                        }
                        if (showPlanner) {
                            Text("Добавь выбранную активность на выбранное время.", color = Muted, fontSize = 12.sp)
                            Button(onClick = { plannedActivities = plannedActivities + (activity + " · через " + timeOffset + " ч · " + durationText + " мин") }, modifier = Modifier.fillMaxWidth()) { Text("＋ Добавить занятие") }
                            plannedActivities.forEachIndexed { index, item ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(item, color = White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { plannedActivities = plannedActivities.filterIndexed { i, _ -> i != index } }) { Text("Убрать") }
                                }
                            }
                        }
                    }
                }
                Text("Прогноз от Open-Meteo. Если изменишь время выхода, обнови прогноз для выбранного часа.", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        Text(value, color = White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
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
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) Accent else Color.White.copy(alpha = 0.08f)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                        Text(value, color = if (active) Ink else White, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun OutfitRecommendation(activity: String, intensity: String, weather: WeatherData?) {
    val temp = weather?.coldestFeelsLike ?: 8.0
    val cold = temp < 5
    val warm = temp >= 16
    val sport = activity == "Бег" || activity == "Велосипед"
    val top = if (sport) "Спортивный лонгслив" else if (cold) "Термобельё и лонгслив" else "Футболка или лонгслив"
    val mid = if (warm || (sport && intensity == "Высокая")) "Без утепляющего слоя" else if (cold) "Тёплый флис или толстовка" else "Лёгкая флиска"
    val jacket = if (weather != null && (weather.windKmh > 25 || weather.precipitationChance > 45)) "Защитная куртка от ветра/дождя" else if (warm) "Лёгкая ветровка" else "Демисезонная куртка"

    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("ТВОЙ КОМПЛЕКТ", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text("Для активности «$activity»", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClothingTile(Modifier.weight(1f), "ВЕРХ", top, "👕")
                ClothingTile(Modifier.weight(1f), "УТЕПЛЕНИЕ", mid, "🧥")
                ClothingTile(Modifier.weight(1f), "ОБУВЬ", "Закрытая обувь", "👟")
            }
            RecommendationLine("01", "Базовый слой", top)
            RecommendationLine("02", "Утепление", mid)
            RecommendationLine("03", "Внешний слой", jacket)
            RecommendationLine("04", "Низ и аксессуары", if (sport) "Спортивные брюки; перчатки при прохладе" else "Брюки; шарф при ветре")
            Text(
                if (weather == null) "Загрузи прогноз, чтобы рекомендация учитывала реальную температуру, ветер и осадки."
                else "За время выхода по ощущениям будет от ${weather.coldestFeelsLike.toInt()}° до ${weather.warmestFeelsLike.toInt()}°. Учтены ветер и осадки.",
                color = Muted, fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ClothingTile(modifier: Modifier, label: String, item: String, emoji: String) {
    Column(modifier.background(Color(0xFF2B4358), RoundedCornerShape(15.dp)).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 33.sp)
        Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(item, color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp)
    }
}

@Composable
private fun RecommendationLine(number: String, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).background(Accent.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
            Text(number, color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Column {
            Text(title, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
    }
}
