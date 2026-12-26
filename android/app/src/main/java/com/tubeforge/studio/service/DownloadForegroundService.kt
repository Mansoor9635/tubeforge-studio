package com.tubeforge.studio.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.tubeforge.studio.TubeForgeApp
import com.tubeforge.studio.data.JobRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps active downloads and conversions alive after the user leaves or swipes away the UI,
 * with live Pause / Cancel actions in the system notification shade.
 */
class DownloadForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.tubeforge.studio.action.START_SYNC"

        fun start(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val coordinator = (application as TubeForgeApp).coordinator
        when (intent?.action) {
            DownloadNotifications.ACTION_PAUSE -> {
                intent.getStringExtra(DownloadNotifications.EXTRA_JOB_ID)?.let(coordinator::pauseJob)
            }
            DownloadNotifications.ACTION_CANCEL -> {
                intent.getStringExtra(DownloadNotifications.EXTRA_JOB_ID)?.let(coordinator::cancelJob)
            }
        }

        val active = coordinator.activeJobs()
        promoteForeground(active)

        if (observerJob == null) {
            observerJob = scope.launch {
                coordinator.jobsFlow.collectLatest { jobs ->
                    val running = jobs.filter { it.isActive }
                    if (running.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        val notif = DownloadNotifications.buildProgressNotification(this@DownloadForegroundService, running)
                        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.notify(DownloadNotifications.FOREGROUND_ID, notif)
                    }
                }
            }
        }

        if (active.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun promoteForeground(active: List<JobRecord>) {
        val notification = DownloadNotifications.buildProgressNotification(this, active)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    DownloadNotifications.FOREGROUND_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(DownloadNotifications.FOREGROUND_ID, notification)
            }
        }
    }

    override fun onDestroy() {
        observerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }
}
