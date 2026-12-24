package com.maxim.dressweather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.location.Location
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.work.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

fun Context.widgetPrefs() = getSharedPreferences("widget", Context.MODE_PRIVATE)

class WeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context)
        schedule(context)
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }

    companion object {
        private const val PERIODIC = "weather-widget"
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetWorker>(30, TimeUnit.MINUTES)
                .setConstraints(online)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        private fun ids(context: Context) =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))

        fun refreshNow(context: Context) {
            if (ids(context).isEmpty()) return
            val request = OneTimeWorkRequestBuilder<WidgetWorker>().setConstraints(online).build()
            WorkManager.getInstance(context).enqueueUniqueWork("weather-widget-now", ExistingWorkPolicy.REPLACE, request)
        }

        // Сохраняет свежий прогноз и перерисовывает виджет
        fun show(context: Context, data: WeatherData) {
            val prefs = context.widgetPrefs()
            // Как в приложении по умолчанию: самое холодное за ближайшие 2 часа
            val coldest = data.hours.take(3).minByOrNull { it.feelsLike }
            val temp = adjustedTemp(
                coldest?.feelsLike ?: data.feelsLike,
                prefs.getString("age", "Не выбрано")!!,
                prefs.getString("cold", "Обычно")!!
            ) - prefs.getFloat("bias_Прогулка", 0f)
            prefs.edit()
                .putString("temp", "${data.temperature.roundToInt()}°")
                .putString("icon", data.icon)
                .putString("outfit", shortOutfit(temp))
                .putString("time", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                .apply()
            render(context)
        }

        private fun render(context: Context) {
            val prefs = context.widgetPrefs()
            val views = RemoteViews(context.packageName, R.layout.widget_weather)
            views.setTextViewText(R.id.temp, prefs.getString("temp", "—"))
            views.setTextViewText(R.id.outfit, prefs.getString("outfit", "Откройте приложение и обновите погоду"))
            views.setTextViewText(R.id.time, prefs.getString("time", null)?.let { "Обновлено в $it" } ?: "")
            val bitmap = ImageBitmap(144, 144)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(144f, 144f)) {
                drawWeatherIcon(prefs.getString("icon", "🌤️")!!)
            }
            views.setImageViewBitmap(R.id.icon, bitmap.asAndroidBitmap())
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.root, open)
            AppWidgetManager.getInstance(context).updateAppWidget(ids(context), views)
        }

        fun shortOutfit(temp: Double) = when {
            temp >= 25 -> "Футболка и лёгкий низ"
            temp >= 15 -> "Футболка/лонгслив и лёгкая куртка"
            temp >= 5 -> "Свитшот и демисезонная куртка"
            temp >= 0 -> "Джемпер и плотная демисезонная куртка"
            temp > -5 -> "Свитер и утеплённая демисезонная куртка"
            temp > -10 -> "Тёплый свитер и хорошая демисезонная куртка"
            temp > -15 -> "Тёплый слой и зимняя куртка"
            temp > -20 -> "Утепляющий слой и тёплая зимняя куртка"
            temp > -25 -> "Несколько тёплых слоёв и зимняя обувь"
            temp > -30 -> "Морозозащитные слои, тёплая шапка и варежки"
            else -> "Одежда для сильного мороза; сократи время на улице"
        }
    }
}

// Фоновое обновление по последним координатам из приложения
class WidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.widgetPrefs()
        if (!prefs.contains("lat")) return Result.success()
        val location = Location("saved").apply {
            latitude = prefs.getString("lat", "0")!!.toDouble()
            longitude = prefs.getString("lon", "0")!!.toDouble()
        }
        return try {
            val data = WeatherRepository.load(location)
            ForecastCache.save(applicationContext, data)
            WeatherWidget.show(applicationContext, data)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
