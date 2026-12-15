package ru.harness.dela

import android.app.Application
import ru.harness.dela.widget.RefreshWorker

class DelaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Виджет обновляется сам раз в 15 минут (минимум WorkManager) и сразу
        // после каждого действия в приложении.
        RefreshWorker.schedule(this)
        if (Outbox.all(this).isNotEmpty()) SyncWorker.kick(this)
        Usage.log(this, "app.start")
    }
}
