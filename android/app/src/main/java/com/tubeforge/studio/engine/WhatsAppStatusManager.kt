package com.tubeforge.studio.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.tubeforge.studio.data.LocalStorageStore
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.WhatsAppStatusItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WhatsAppStatusManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "tubeforge_whatsapp_prefs"
        private const val KEY_WA_TREE_URI = "wa_tree_uri"
        private const val KEY_WA_BIZ_TREE_URI = "wa_biz_tree_uri"
        private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp")
        private val VIDEO_EXTS = setOf("mp4", "3gp", "mkv", "webm")
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val thumbCache = ConcurrentHashMap<String, Bitmap>()

    fun buildFolderPickerIntent(isBusiness: Boolean = false): Intent {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val relPath = if (isBusiness) {
                    "Android%2Fmedia%2Fcom.whatsapp.w4b%2FWhatsApp%20Business%2FMedia%2F.Statuses"
                } else {
                    "Android%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2F.Statuses"
                }
                val initialUri = Uri.parse("content://com.android.externalstorage.documents/document/primary%3A$relPath")
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            }
        }
        return intent
    }

    fun persistTreePermission(uri: Uri, isBusiness: Boolean = false) {
        val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, takeFlags) }
        prefs.edit()
            .putString(if (isBusiness) KEY_WA_BIZ_TREE_URI else KEY_WA_TREE_URI, uri.toString())
            .apply()
    }

    fun hasGrantedFolder(isBusiness: Boolean = false): Boolean {
        val saved = prefs.getString(if (isBusiness) KEY_WA_BIZ_TREE_URI else KEY_WA_TREE_URI, null)
        if (!saved.isNullOrBlank()) {
            val uri = Uri.parse(saved)
            val stillValid = context.contentResolver.persistedUriPermissions.any {
                it.uri == uri && it.isReadPermission
            }
            if (stillValid) return true
        }
        // Check legacy readable path on Android 10 and earlier
        val legacyDir = legacyStatusesDir(isBusiness)
        return legacyDir.isDirectory && legacyDir.canRead()
    }

    private fun legacyStatusesDir(isBusiness: Boolean): File {
        @Suppress("DEPRECATION")
        val extRoot = Environment.getExternalStorageDirectory()
        val scoped = if (isBusiness) {
            File(extRoot, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses")
        } else {
            File(extRoot, "Android/media/com.whatsapp/WhatsApp/Media/.Statuses")
        }
        if (scoped.isDirectory) return scoped
        return if (isBusiness) {
            File(extRoot, "WhatsApp Business/Media/.Statuses")
        } else {
            File(extRoot, "WhatsApp/Media/.Statuses")
        }
    }

    suspend fun loadStatuses(isBusiness: Boolean = false): List<WhatsAppStatusItem> =
        withContext(Dispatchers.IO) {
            val sourceLabel = if (isBusiness) "WA Business" else "WhatsApp"
            val saved = prefs.getString(if (isBusiness) KEY_WA_BIZ_TREE_URI else KEY_WA_TREE_URI, null)
            if (!saved.isNullOrBlank()) {
                val treeUri = Uri.parse(saved)
                val items = queryTreeUri(treeUri, sourceLabel)
                if (items != null) return@withContext items
            }

            // Fallback to direct File listing on Android <= 10 (or if accessible)
            val dir = legacyStatusesDir(isBusiness)
            if (dir.isDirectory && dir.canRead()) {
                return@withContext dir.listFiles()
                    ?.filter { it.isFile && !it.name.equals(".nomedia", ignoreCase = true) }
                    ?.mapNotNull { file ->
                        val ext = file.extension.lowercase()
                        val isVideo = ext in VIDEO_EXTS
                        val isImage = ext in IMAGE_EXTS
                        if (!isVideo && !isImage) return@mapNotNull null
                        WhatsAppStatusItem(
                            id = file.absolutePath,
                            name = file.name,
                            uriString = Uri.fromFile(file).toString(),
                            isVideo = isVideo,
                            sizeBytes = file.length(),
                            lastModifiedMs = file.lastModified(),
                            mimeType = LocalValidators.guessMimeType(file.name),
                            sourceLabel = sourceLabel,
                        )
                    }
                    ?.sortedByDescending { it.lastModifiedMs }
                    .orEmpty()
            }
            emptyList()
        }

    private fun queryTreeUri(treeUri: Uri, sourceLabel: String): List<WhatsAppStatusItem>? {
        return runCatching {
            val resolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            val results = mutableListOf<WhatsAppStatusItem>()
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    if (name.equals(".nomedia", ignoreCase = true) || name.startsWith(".")) continue
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val mime = cursor.getString(mimeCol)?.takeIf { it.isNotBlank() } ?: LocalValidators.guessMimeType(name)
                    val isVideo = ext in VIDEO_EXTS || mime.startsWith("video/")
                    val isImage = ext in IMAGE_EXTS || mime.startsWith("image/")
                    if (!isVideo && !isImage) continue

                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val size = if (cursor.isNull(sizeCol)) 0L else cursor.getLong(sizeCol)
                    val mod = if (cursor.isNull(modCol)) 0L else cursor.getLong(modCol)
                    results.add(
                        WhatsAppStatusItem(
                            id = docId,
                            name = name,
                            uriString = docUri.toString(),
                            isVideo = isVideo,
                            sizeBytes = size,
                            lastModifiedMs = mod,
                            mimeType = mime,
                            sourceLabel = sourceLabel,
                        )
                    )
                }
            }
            results.sortedByDescending { it.lastModifiedMs }
        }.getOrNull()
    }

    suspend fun loadVideoThumbnail(item: WhatsAppStatusItem): Bitmap? = withContext(Dispatchers.IO) {
        if (!item.isVideo) return@withContext null
        thumbCache[item.id]?.let { return@withContext it }
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(item.uriString))
                val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                if (frame != null) {
                    if (thumbCache.size > 40) thumbCache.clear()
                    thumbCache[item.id] = frame
                }
                frame
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    suspend fun saveStatusToDownloads(item: WhatsAppStatusItem): String = withContext(Dispatchers.IO) {
        val srcUri = Uri.parse(item.uriString)
        val safeName = "WA_${LocalValidators.sanitizeFilename(item.name.substringBeforeLast('.'), "status")}.${item.name.substringAfterLast('.', if (item.isVideo) "mp4" else "jpg")}"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, item.mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TubeForgeStudio")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create entry in Downloads folder.")
            try {
                resolver.openInputStream(srcUri)?.use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    } ?: throw IOException("Could not open Downloads output stream.")
                } ?: throw IOException("Could not read WhatsApp status file.")
                resolver.update(destUri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            } catch (exc: Exception) {
                resolver.delete(destUri, null, null)
                throw exc
            }
            "Downloads/TubeForgeStudio/$safeName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "TubeForgeStudio")
            dir.mkdirs()
            val dest = File(dir, safeName)
            context.contentResolver.openInputStream(srcUri)?.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
            } ?: throw IOException("Could not read WhatsApp status file.")
            dest.absolutePath
        }
    }

    suspend fun importStatusToWorkspace(item: WhatsAppStatusItem, store: LocalStorageStore): Pair<MediaFileRecord, File> =
        withContext(Dispatchers.IO) {
            val srcUri = Uri.parse(item.uriString)
            val ext = item.name.substringAfterLast('.', if (item.isVideo) "mp4" else "jpg").lowercase()
            val stem = "WA_${LocalValidators.sanitizeFilename(item.name.substringBeforeLast('.'), "status")}"
            val unique = UUID.randomUUID().toString().replace("-", "").take(6)
            val destFile = File(store.downloadsDir, "${stem}_$unique.$ext")
            try {
                context.contentResolver.openInputStream(srcUri)?.use { input ->
                    FileOutputStream(destFile).use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
                } ?: throw IOException("Could not read WhatsApp status file.")
                if (!destFile.isFile || destFile.length() == 0L) {
                    throw IOException("Status file was empty.")
                }
                val displayName = "$stem.$ext"
                val rec = store.registerFile(destFile, "download", displayName, item.mimeType, null)
                rec to destFile
            } catch (exc: Exception) {
                destFile.delete()
                throw exc
            }
        }
}
