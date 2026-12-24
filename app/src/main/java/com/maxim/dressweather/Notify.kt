package com.maxim.dressweather

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

// Утреннее уведомление около 07:30
class MorningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = context.widgetPrefs()
        if (!prefs.contains("lat")) return Result.success()
        val location = Favorite("", prefs.getString("lat", "0")!!.toDouble(), prefs.getString("lon", "0")!!.toDouble()).location()
        val data = runCatching { WeatherRepository.load(location) }.getOrNull() ?: return Result.retry()
        WeatherWidget.show(context, data)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("morning", "Утренний совет", NotificationManager.IMPORTANCE_DEFAULT))
        val notification = NotificationCompat.Builder(context, "morning")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Сейчас ${prefs.getString("temp", "")}")
            .setContentText(prefs.getString("outfit", ""))
            .build()
        try { NotificationManagerCompat.from(context).notify(1, notification) } catch (_: SecurityException) { }
        return Result.success()
    }

    companion object {
        fun set(context: Context, enabled: Boolean) {
            context.widgetPrefs().edit().putBoolean("morning", enabled).apply()
            val work = WorkManager.getInstance(context)
            if (!enabled) { work.cancelUniqueWork("morning"); return }
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(7, 30)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val request = PeriodicWorkRequestBuilder<MorningWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
                .build()
            work.enqueueUniquePeriodicWork("morning", ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}


class PlannedEventReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val title = inputData.getString("title") ?: "Запланированное занятие"
        val date = runCatching { LocalDate.parse(inputData.getString("date")) }.getOrNull() ?: return Result.failure()
        val start = runCatching { LocalTime.parse(inputData.getString("start")) }.getOrNull() ?: return Result.failure()
        val prefs = context.widgetPrefs()
        val lat = prefs.getString("lat", null)?.toDoubleOrNull() ?: return Result.success()
        val lon = prefs.getString("lon", null)?.toDoubleOrNull() ?: return Result.success()
        val location = android.location.Location("saved").apply { latitude = lat; longitude = lon }
        val weather = runCatching { WeatherRepository.load(location) }.getOrNull()
            ?: ForecastCache.load(context)?.first
            ?: return Result.retry()
        val eventTime = date.atTime(start)
        val point = weather.hours.minByOrNull {
            kotlin.math.abs(java.time.Duration.between(eventTime, it.time).toMinutes())
        }
        val rawFeels = point?.feelsLike ?: weather.feelsLike
        val age = prefs.getString("age", "Не выбрано") ?: "Не выбрано"
        val cold = prefs.getString("cold", "Обычно") ?: "Обычно"
        val adjusted = adjustedTemp(rawFeels, age, cold) - prefs.getFloat("bias_Прогулка", 0f)
        val outfit = WeatherWidget.shortOutfit(adjusted)
        val extras = buildList {
            if (point != null && (point.code in 51..67 || point.code in 80..82 || point.precipitationChance >= 45)) {
                add("Возможны осадки — возьми зонт или непромокаемую верхнюю одежду.")
            }
            if ((point?.windKmh ?: weather.windKmh) >= 25) add("Ветрено — лучше выбрать непродуваемую куртку.")
            if (adjusted <= 5 && !prefs.getBoolean("noHat", false)) add("Не забудь шапку.")
            if (adjusted <= 0) add("Пригодятся перчатки.")
        }
        val message = buildString {
            append("Ощущается как ${adjusted.toInt()} °C. ${outfit}.")
            if (extras.isNotEmpty()) append(" ").append(extras.joinToString(" "))
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("planned_events", "Напоминания о планах", NotificationManager.IMPORTANCE_HIGH)
        )
        val notification = NotificationCompat.Builder(context, "planned_events")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Через 10 минут: ${title}")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(("${date}_${start}_${title}").hashCode(), notification)
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        }
    }
}

internal object PlannedEventReminders {
    private fun workName(event: PlannedEvent) =
        "planned_event_${event.date}_${event.start}_${event.title.hashCode()}"

    fun schedule(context: Context, event: PlannedEvent) {
        val work = WorkManager.getInstance(context)
        val name = workName(event)
        if (!event.notifyBefore) {
            work.cancelUniqueWork(name)
            return
        }
        val reminderTime = event.startDateTime.minusMinutes(10)
        val delay = java.time.Duration.between(LocalDateTime.now(), reminderTime).toMillis()
        if (delay <= 0) {
            work.cancelUniqueWork(name)
            return
        }
        val request = OneTimeWorkRequestBuilder<PlannedEventReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    "title" to event.title,
                    "date" to event.date.toString(),
                    "start" to event.start.toString()
                )
            )
            .build()
        work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, event: PlannedEvent) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(event))
    }

    fun scheduleAll(context: Context) {
        PlannedEventStore.load(context).forEach { schedule(context, it) }
    }
}
