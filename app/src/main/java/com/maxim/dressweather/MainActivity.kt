package com.maxim.dressweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
        setContent {
            DressWeatherTheme {
                DressWeatherApp()
            }
        }
    }
}

private val Ink = Color(0xFF101827)
private val Panel = Color(0xFF1B293B)
private val Muted = Color(0xFF9EADBF)
private val Accent = Color(0xFF9BD8CB)

@Composable
private fun DressWeatherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Ink,
            surface = Panel,
            onPrimary = Ink,
            onBackground = Color(0xFFF4F7FA),
            onSurface = Color(0xFFF4F7FA)
        ),
        content = content
    )
}

@Composable
private fun DressWeatherApp() {
    var selectedActivity by remember { mutableStateOf("Прогулка") }
    val activities = listOf("Прогулка", "Бег", "Велосипед", "Учёба")

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Ink
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF20364A), Ink, Color(0xFF111C2B))
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DRESS WEATHER",
                        color = Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "Что надеть сегодня?",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color.White.copy(alpha = 0.09f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⌖", fontSize = 25.sp, color = Accent)
                }
            }

            WeatherCard()

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Чем планируешь заниматься?", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activities.chunked(2).forEach { rowActivities ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowActivities.forEach { activity ->
                                val isSelected = selectedActivity == activity
                                Button(
                                    onClick = { selectedActivity = activity },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Accent else Color.White.copy(alpha = 0.08f),
                                        contentColor = if (isSelected) Ink else Color.White
                                    )
                                ) {
                                    Text(activity, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (rowActivities.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = 0.92f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Рекомендация для тебя", color = Accent, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Для активности «$selectedActivity»",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Здесь появится подбор одежды с учётом ощущаемой температуры, ветра, влажности и осадков.",
                        color = Muted,
                        lineHeight = 21.sp
                    )
                    Text(
                        text = "Следующий шаг — подключить реальные погодные данные и алгоритм слоёв одежды.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
            }

            Text(
                text = "Пока демонстрационный экран · погодные данные ещё не подключены",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun WeatherCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF31475B).copy(alpha = 0.88f))
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text("ТВОЁ МЕСТОПОЛОЖЕНИЕ", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp)
                    Text("Определим автоматически", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Text("☁️", fontSize = 34.sp)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("+8°", fontSize = 62.sp, fontWeight = FontWeight.Light, lineHeight = 64.sp)
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text("Облачно", fontWeight = FontWeight.SemiBold)
                    Text("Ощущается как +5°", color = Muted, fontSize = 12.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
