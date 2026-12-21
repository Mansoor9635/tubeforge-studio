package com.tubeforge.studio.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment

object DownloadHelper {
    fun enqueueDownload(
        context: Context,
        url: String,
        filename: String,
        mimeType: String?,
    ): Long {
        val safeName = filename.replace(Regex("[\\\\/:*?\"<>|]+"), "_").ifBlank { "tubeforge_media" }
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(safeName)
            .setDescription("Downloading from TubeForge Studio")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "TubeForgeStudio/$safeName")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        if (!mimeType.isNullOrBlank()) {
            request.setMimeType(mimeType)
        }

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return manager.enqueue(request)
    }
}
