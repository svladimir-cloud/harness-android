package ru.harness.dela.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ru.harness.dela.Api
import ru.harness.dela.Prefs
import ru.harness.dela.Usage
import java.util.concurrent.TimeUnit

// Свежие данные «Сейчас» с сервера → кэш → виджет.
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!Prefs.configured(applicationContext)) return Result.success()
        return try {
            if (ru.harness.dela.Outbox.all(applicationContext).isNotEmpty()) ru.harness.dela.SyncWorker.kick(applicationContext)
            Api(applicationContext).nowRaw()
            NowWidget().updateAll(applicationContext)
            Usage.flush(applicationContext)
            Result.success()
        } catch (e: Exception) {
            // Без сети виджет показывает кэш; повторим по расписанию.
            NowWidget().updateAll(applicationContext)
            Result.success()
        }
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).setConstraints(online).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("now-refresh", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        // Только перерисовать виджет из кэша (без сети).
        fun refreshWidget(context: Context) {
            val req = OneTimeWorkRequestBuilder<WidgetRedrawWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork("widget-redraw", ExistingWorkPolicy.REPLACE, req)
        }

        fun refreshNow(context: Context) {
            val req = OneTimeWorkRequestBuilder<RefreshWorker>().setConstraints(online).build()
            WorkManager.getInstance(context).enqueueUniqueWork("now-refresh-once", ExistingWorkPolicy.REPLACE, req)
        }
    }
}

class WidgetRedrawWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        NowWidget().updateAll(applicationContext)
        return Result.success()
    }
}
