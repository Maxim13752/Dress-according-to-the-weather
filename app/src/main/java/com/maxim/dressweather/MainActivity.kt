package com.maxim.dressweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DressWeatherTheme { DressWeatherApp() } }
    }
}

private val Ink = Color(0xFF0B1220)
private val Panel = Color(0xFF172438)
private val PanelLight = Color(0xFF20334A)
private val Muted = Color(0xFFA8B6C8)
private val Accent = Color(0xFF9CE4D2)
private val White = Color(0xFFF5F8FC)

@Composable
private fun DressWeatherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Ink,
            surface = Panel,
            onPrimary = Ink,
            onBackground = White,
            onSurface = White
        ),
        content = content
    )
}

@Composable
private fun DressWeatherApp() {
    var activity by remember { mutableStateOf("Бег") }
    var duration by remember { mutableStateOf("60 мин") }
    var intensity by remember { mutableStateOf("Умеренная") }
    var startTime by remember { mutableStateOf("Через час") }

    val activities = listOf("Прогулка", "Бег", "Велосипед", "Учёба", "Отдых")
    val durations = listOf("15 мин", "30 мин", "60 мин", "90 мин", "2 часа")
    val intensities = listOf("Лёгкая", "Умеренная", "Высокая")
    val startTimes = listOf("Сейчас", "Через час", "Вечером")

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF1D3850), Ink, Color(0xFF101A2A))))
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("DRESS WEATHER", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("Одежда по погоде", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = White)
                        Text("Комфорт начинается с правильного слоя", color = Muted, fontSize = 12.sp)
                    }
                    Box(Modifier.size(46.dp).background(Color.White.copy(alpha = 0.08f), CircleShape).border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                        Text("☼", fontSize = 27.sp, color = Accent)
                    }
                }

                WeatherCard()

                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    SectionTitle("Твои планы", "Подберём одежду под то, чем ты займёшься")
                    Text("Активность", color = Muted, fontSize = 12.sp)
                    ChoiceGrid(activities, activity) { activity = it }
                    Text("Продолжительность", color = Muted, fontSize = 12.sp)
                    ChoiceRow(durations, duration) { duration = it }
                    Text("Интенсивность", color = Muted, fontSize = 12.sp)
                    ChoiceRow(intensities, intensity) { intensity = it }
                    Text("Когда выходишь?", color = Muted, fontSize = 12.sp)
                    ChoiceRow(startTimes, startTime) { startTime = it }
                }

                RecommendationCard(activity, duration, intensity, startTime)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Как мы подбираем одежду", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text("Учитываем не только температуру, но и ветер, влажность, осадки, длительность и интенсивность активности. Для спорта важны отвод влаги и защита от ветра, для прогулки — тепло и комфорт.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                }

                Text("Демонстрационный прогноз · подключение реальной погоды — следующий этап", color = Muted.copy(alpha = 0.75f), fontSize = 10.sp, lineHeight = 14.sp)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun WeatherCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A435A).copy(alpha = 0.88f))
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ПОГОДА СЕЙЧАС", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Местоположение пока не задано", color = Muted, fontSize = 12.sp)
                }
                Text("☁️", fontSize = 32.sp)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("+8°", fontSize = 64.sp, fontWeight = FontWeight.Light, lineHeight = 66.sp)
                Column(Modifier.padding(bottom = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Облачно", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("Ощущается как +5°", color = Muted, fontSize = 12.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                WeatherMetric("Влажность", "72%")
                WeatherMetric("Ветер", "14 км/ч")
                WeatherMetric("Осадки", "20%")
            }
        }
    }
}

@Composable
private fun WeatherMetric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ChoiceGrid(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    items.chunked(3).forEach { group ->
        ChoiceRow(group, selected, onSelect)
    }
}

@Composable
private fun ChoiceRow(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
        items.forEach { item ->
            val active = item == selected
            Button(
                onClick = { onSelect(item) },
                modifier = Modifier.weight(1f).height(42.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (active) Accent else Color.White.copy(alpha = 0.075f),
                    contentColor = if (active) Ink else White
                )
            ) {
                Text(item, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
        repeat((3 - items.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun RecommendationCard(activity: String, duration: String, intensity: String, startTime: String) {
    val isSport = activity == "Бег" || activity == "Велосипед"
    val baseLayer = if (isSport) "Термолонгслив или синтетическая спортивная футболка" else "Футболка или тонкий лонгслив"
    val middleLayer = if (isSport && intensity == "Высокая") "При высокой интенсивности утепляющий слой обычно не нужен" else "Лёгкая флиска или тонкая толстовка"
    val outerLayer = if (activity == "Велосипед") "Ветрозащитная куртка с хорошей вентиляцией" else "Лёгкая ветровка или демисезонная куртка"
    val note = if (isSport) "Во время движения тело вырабатывает больше тепла. Не надевай слишком много слоёв; выбирай материалы, которые отводят влагу, и защищайся от ветра." else "Для спокойной активности важнее сохранить тепло. Если долго стоишь на улице, добавь утепляющий слой."

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = 0.96f))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ПОДБОР ОБРАЗА", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Box(Modifier.background(Accent.copy(alpha = 0.13f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp)) {
                    Text("Черновая рекомендация", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Для активности «$activity»", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("$duration · $intensity · $startTime", color = Muted, fontSize = 12.sp)
            OutfitPreview(isSport, activity == "Велосипед")
            ClothingLayer("01", "Базовый слой", baseLayer, "Альтернатива: влагоотводящая футболка или спортивный лонгслив")
            ClothingLayer("02", "Утепление", middleLayer, "Альтернатива: тонкий флис или второй лёгкий слой")
            ClothingLayer("03", "Внешний слой", outerLayer, "При дожде замени на лёгкую водонепроницаемую куртку")
            ClothingLayer("04", "Низ и аксессуары", if (isSport) "Спортивные брюки или тайтсы; тонкие перчатки по ощущениям" else "Брюки, закрытая обувь; при ветре пригодится шарф", "Для дождя выбирай обувь с нескользящей подошвой")
            Box(Modifier.fillMaxWidth().background(PanelLight, RoundedCornerShape(16.dp)).padding(13.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Почему так?", color = Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(note, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun ClothingLayer(number: String, title: String, description: String, alternative: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(30.dp).background(Accent.copy(alpha = 0.13f), CircleShape), contentAlignment = Alignment.Center) {
            Text(number, color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(description, color = White, fontSize = 12.sp, lineHeight = 17.sp)
            Text(alternative, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun OutfitPreview(isSport: Boolean, cycling: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("ТВОЙ КОМПЛЕКТ", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutfitItem(Modifier.weight(1f), "Верх", if (cycling) "Куртка" else if (isSport) "Лонгслив" else "Свитшот", 0)
            OutfitItem(Modifier.weight(1f), "Низ", if (isSport) "Спорт. брюки" else "Брюки", 1)
            OutfitItem(Modifier.weight(1f), "Обувь", if (cycling) "Кроссовки" else "Закрытая", 2)
        }
    }
}

@Composable
private fun OutfitItem(modifier: Modifier, label: String, name: String, type: Int) {
    Column(
        modifier = modifier.background(Color(0xFF22364A), RoundedCornerShape(17.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
            val w = size.width
            val h = size.height
            val garment = when (type) {
                0 -> Color(0xFF78B8B0)
                1 -> Color(0xFF526B91)
                else -> Color(0xFFB8C5D3)
            }
            if (type == 0) {
                val p = Path().apply {
                    moveTo(w * .32f, h * .12f); lineTo(w * .18f, h * .2f)
                    lineTo(w * .08f, h * .52f); lineTo(w * .2f, h * .58f)
                    lineTo(w * .28f, h * .39f); lineTo(w * .28f, h * .88f)
                    lineTo(w * .72f, h * .88f); lineTo(w * .72f, h * .39f)
                    lineTo(w * .8f, h * .58f); lineTo(w * .92f, h * .52f)
                    lineTo(w * .82f, h * .2f); lineTo(w * .68f, h * .12f)
                    quadraticTo(w * .5f, h * .25f, w * .32f, h * .12f); close()
                }
                drawPath(p, garment)
                drawLine(Color.White.copy(alpha = .55f), Offset(w*.5f,h*.24f), Offset(w*.5f,h*.85f), 2.dp.toPx())
            } else if (type == 1) {
                val p = Path().apply {
                    moveTo(w*.25f,h*.12f); lineTo(w*.75f,h*.12f); lineTo(w*.7f,h*.88f)
                    lineTo(w*.55f,h*.88f); lineTo(w*.5f,h*.42f); lineTo(w*.45f,h*.88f)
                    lineTo(w*.3f,h*.88f); close()
                }
                drawPath(p, garment)
                drawLine(Color.White.copy(alpha=.35f),Offset(w*.5f,h*.2f),Offset(w*.5f,h*.4f),2.dp.toPx())
            } else {
                drawRoundRect(garment, Offset(w*.12f,h*.48f), Size(w*.76f,h*.27f), androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()))
                drawRoundRect(Color(0xFF8293A7), Offset(w*.18f,h*.67f), Size(w*.64f,h*.12f), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
            }
        }
        Text(label, color = Muted, fontSize = 10.sp)
        Text(name, color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
    }
}
