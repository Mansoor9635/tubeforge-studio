package com.tubeforge.studio.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tubeforge.studio.MainActivity
import com.tubeforge.studio.R
import com.tubeforge.studio.data.JobRecord
import kotlin.math.roundToInt

object DownloadNotifications {
    const val CHANNEL_PROGRESS = "tubeforge_downloads_progress"
    const val CHANNEL_COMPLETE = "tubeforge_downloads_complete"
    const val FOREGROUND_ID = 4100

    const val ACTION_PAUSE = "com.tubeforge.studio.action.PAUSE"
    const val ACTION_CANCEL = "com.tubeforge.studio.action.CANCEL"
    const val EXTRA_JOB_ID = "job_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            "Active downloads",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Live progress while saving or converting media."
            setShowBadge(false)
        }
        val completeChannel = NotificationChannel(
            CHANNEL_COMPLETE,
            "Finished downloads",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when a download finishes or needs attention."
        }
        nm.createNotificationChannel(progressChannel)
        nm.createNotificationChannel(completeChannel)
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun openDownloadsIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "downloads")
        }
        return PendingIntent.getActivity(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildProgressNotification(
        context: Context,
        activeJobs: List<JobRecord>,
    ): Notification {
        ensureChannels(context)
        val primary = activeJobs.firstOrNull()
        val pct = primary?.progress?.roundToInt()?.coerceIn(0, 100) ?: 0
        val title = when {
            activeJobs.size > 1 -> "${activeJobs.size} downloads in progress"
            primary != null -> primary.title.ifBlank { "Saving media" }
            else -> "Preparing download"
        }
        val subtitle = buildList {
            if (primary != null) {
                if (primary.status == "converting") add("Finishing")
                else if (primary.status == "queued") add("Queued")
                else add("$pct%")
                primary.speed?.takeIf { it.isNotBlank() }?.let(::add)
                primary.eta?.takeIf { it.isNotBlank() }?.let { add("$it left") }
            }
        }.joinToString(" · ").ifBlank { "Working in background" }

        val builder = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openDownloadsIntent(context))
            .setProgress(100, pct, primary == null || primary.status == "queued" || primary.status == "inspecting")

        if (primary != null) {
            val isDownload = primary.kind != "media_conversion"
            if (isDownload) {
                val pauseIntent = PendingIntent.getService(
                    context,
                    primary.jobId.hashCode(),
                    Intent(context, DownloadForegroundService::class.java).apply {
                        action = ACTION_PAUSE
                        putExtra(EXTRA_JOB_ID, primary.jobId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                builder.addAction(0, "Pause", pauseIntent)
            }
            val cancelIntent = PendingIntent.getService(
                context,
                primary.jobId.hashCode() + 1,
                Intent(context, DownloadForegroundService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_JOB_ID, primary.jobId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Cancel", cancelIntent)
        }
        return builder.build()
    }

    fun notifyComplete(context: Context, job: JobRecord) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notif = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Saved successfully")
            .setContentText(job.outputFilename ?: job.title)
            .setAutoCancel(true)
            .setContentIntent(openDownloadsIntent(context))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(job.jobId.hashCode(), notif)
        }
    }

    fun notifyFailed(context: Context, job: JobRecord, friendlyMessage: String) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notif = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Couldn't save this file")
            .setContentText(friendlyMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${job.title}: $friendlyMessage"))
            .setAutoCancel(true)
            .setContentIntent(openDownloadsIntent(context))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(job.jobId.hashCode(), notif)
        }
    }
}
