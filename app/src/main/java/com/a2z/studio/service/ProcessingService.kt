package com.a2z.studio.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.a2z.studio.A2ZApp
import com.a2z.studio.MainActivity
import com.a2z.studio.R
import com.a2z.studio.engine.Formatters
import com.a2z.studio.model.JobStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Android 14+ mediaProcessing Foreground Service keeping active conversions alive
 * with live determinate progress notifications and one-tap cancel.
 */
class ProcessingService : Service() {
    companion object {
        const val CHANNEL_JOBS = "a2z_jobs"
        const val CHANNEL_DONE = "a2z_done"
        const val NOTIF_ID = 4201
        const val ACTION_ENSURE = "com.a2z.studio.ACTION_ENSURE"
        const val ACTION_CANCEL_ALL = "com.a2z.studio.ACTION_CANCEL_ALL"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as A2ZApp).container
        if (intent?.action == ACTION_CANCEL_ALL) {
            container.jobs.cancelAllActive()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initial = buildNotification("Preparing files\u2026", 0, true, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            startForeground(NOTIF_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
        } else {
            startForeground(NOTIF_ID, initial)
        }

        if (observerJob == null) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            observerJob = serviceScope.launch {
                container.jobs.jobs.collectLatest { list ->
                    val active = list.filter { it.status == JobStatus.RUNNING || it.status == JobStatus.QUEUED }
                    if (active.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@collectLatest
                    }
                    val lead = active.firstOrNull { it.status == JobStatus.RUNNING } ?: active.first()
                    val pct = (lead.progress * 100f).toInt().coerceIn(0, 100)
                    val subtitle = if (lead.etaSeconds > 0) "${lead.statusMessage} \u00B7 ${Formatters.eta(lead.etaSeconds)}"
                    else lead.statusMessage
                    nm.notify(NOTIF_ID, buildNotification(lead.title, pct, lead.progress <= 0.01f, active.size, subtitle))
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(
        title: String,
        progress: Int,
        indeterminate: Boolean,
        activeCount: Int,
        subtitle: String = ""
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ProcessingService::class.java).apply { action = ACTION_CANCEL_ALL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val header = if (activeCount > 1) "$title (+${activeCount - 1} more)" else title
        return NotificationCompat.Builder(this, CHANNEL_JOBS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(header)
            .setContentText(subtitle.ifBlank { "$progress% complete" })
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_cancel), cancelIntent)
            .build()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
