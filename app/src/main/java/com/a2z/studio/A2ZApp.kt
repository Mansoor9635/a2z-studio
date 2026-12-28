package com.a2z.studio

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.a2z.studio.data.A2ZDatabase
import com.a2z.studio.data.JobRepository
import com.a2z.studio.data.PreferencesRepository
import com.a2z.studio.engine.ConcurrencyController
import com.a2z.studio.service.ProcessingService
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class AppContainer(app: Application) {
    val database: A2ZDatabase = A2ZDatabase.get(app)
    val prefs: PreferencesRepository = PreferencesRepository(app)
    val concurrency: ConcurrencyController = ConcurrencyController(app)
    val jobs: JobRepository = JobRepository(app, database, concurrency, prefs)
}

class A2ZApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        createNotificationChannels()
        container = AppContainer(this)
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val jobsChannel = NotificationChannel(
            ProcessingService.CHANNEL_JOBS,
            getString(R.string.notif_channel_jobs),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_jobs_desc)
            setShowBadge(false)
        }
        val doneChannel = NotificationChannel(
            ProcessingService.CHANNEL_DONE,
            getString(R.string.notif_channel_done),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notif_channel_done_desc)
        }
        nm.createNotificationChannel(jobsChannel)
        nm.createNotificationChannel(doneChannel)
    }
}
