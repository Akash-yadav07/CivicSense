package com.civicsense.app

import android.app.Application
import com.civicsense.app.fcm.NotificationHelper
import com.civicsense.app.work.SyncWorker

class CivicSenseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannel(this)
        SyncWorker.enqueue(this) // flush anything left in the offline queue
    }
}
