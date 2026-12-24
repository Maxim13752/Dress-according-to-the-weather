package com.maxim.dressweather

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import java.time.Duration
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
