package com.tubeforge.studio.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.tubeforge.studio.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val updateAvailable: Boolean,
    val releaseUrl: String,
    val releaseName: String,
    val releaseNotes: String,
    val assetName: String?,
    val assetSizeBytes: Long?,
    val assetSha256: String?,
    val downloadUrl: String?,
)

class AppUpdateManager(private val context: Context) {

    companion object {
        private const val GITHUB_REPO = "Mansoor9635/tubeforge-studio"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
        private val ALLOWED_HOSTS = setOf(
            "api.github.com",
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
        )
        private val VERSION_NUM_REGEX = Regex("""\d+""")
        private val SHA256_REGEX = Regex("""SHA-?256[:\s`]*([0-9a-fA-F]{64})""")

        fun parseVersionTuple(version: String): List<Int> {
            val cleaned = version.trim().trimStart('v', 'V')
            val nums = VERSION_NUM_REGEX.findAll(cleaned).mapNotNull { it.value.toIntOrNull() }.take(4).toList()
            return if (nums.isNotEmpty()) nums else listOf(0)
        }

        fun isNewerVersion(latest: String, current: String): Boolean {
            val a = parseVersionTuple(latest).toMutableList()
            val b = parseVersionTuple(current).toMutableList()
            val width = maxOf(a.size, b.size, 3)
            while (a.size < width) a.add(0)
            while (b.size < width) b.add(0)
            for (i in 0 until width) {
                if (a[i] != b[i]) return a[i] > b[i]
            }
            return false
        }

        fun isAllowedUpdateUrl(rawUrl: String): Boolean {
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
            if (uri.scheme?.lowercase() != "https") return false
            val host = uri.host?.lowercase().orEmpty()
            return host in ALLOWED_HOSTS
        }
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(currentVersion: String = BuildConfig.VERSION_NAME): AppUpdateInfo =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TubeForgeStudio-Android/$currentVersion")
                .get()
                .build()

            val body = httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    throw IOException("No published GitHub releases were found yet.")
                }
                if (!resp.isSuccessful) {
                    throw IOException("GitHub update check returned HTTP ${resp.code}.")
                }
                resp.body?.string().orEmpty()
            }
            if (body.isBlank()) {
                throw IOException("Empty response from GitHub Releases API.")
            }

            val root = json.parseToJsonElement(body) as? JsonObject
                ?: throw IOException("Invalid JSON from GitHub Releases API.")

            val tagName = root.str("tag_name")?.trim().orEmpty()
            if (tagName.isEmpty()) {
                throw IOException("Latest GitHub release is missing a version tag.")
            }
            val latestVersion = tagName.trimStart('v', 'V')
            val rawHtmlUrl = root.str("html_url").orEmpty()
            val releaseUrl = if (isAllowedUpdateUrl(rawHtmlUrl)) {
                rawHtmlUrl
            } else {
                "https://github.com/$GITHUB_REPO/releases/latest"
            }
            val releaseName = root.str("name").orEmpty().ifBlank { tagName }
            val releaseBody = root.str("body").orEmpty()
            val notesPreview = releaseBody.trim().let {
                if (it.length > 500) it.take(497).trimEnd() + "..." else it
            }

            val assets = (root["assets"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val apkAsset = assets.firstOrNull { asset ->
                val name = asset.str("name").orEmpty().lowercase()
                val dl = asset.str("browser_download_url").orEmpty()
                name.endsWith(".apk") && isAllowedUpdateUrl(dl)
            }

            val assetName = apkAsset?.str("name")
            val assetSize = apkAsset?.long("size")
            val downloadUrl = apkAsset?.str("browser_download_url")
            val sha256 = if (apkAsset != null && !assetName.isNullOrBlank()) {
                extractSha256(apkAsset, releaseBody, assetName)
            } else {
                null
            }

            AppUpdateInfo(
                currentVersion = currentVersion,
                latestVersion = latestVersion,
                updateAvailable = isNewerVersion(latestVersion, currentVersion),
                releaseUrl = releaseUrl,
                releaseName = releaseName,
                releaseNotes = notesPreview,
                assetName = assetName,
                assetSizeBytes = assetSize,
                assetSha256 = sha256,
                downloadUrl = downloadUrl,
            )
        }

    suspend fun downloadApk(
        info: AppUpdateInfo,
        onProgress: (Float, String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val url = info.downloadUrl
            ?: throw IOException("No APK asset was found in the latest GitHub release.")
        if (!isAllowedUpdateUrl(url)) {
            throw SecurityException("Refusing to download APK from an untrusted host.")
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean older cached APKs before downloading the new one
        updatesDir.listFiles()?.forEach { it.delete() }

        val rawName = info.assetName ?: "TubeForgeStudio-v${info.latestVersion}.apk"
        var safeName = LocalValidators.sanitizeFilename(rawName, fallback = "TubeForgeStudio-update.apk")
        if (!safeName.lowercase().endsWith(".apk")) safeName += ".apk"

        val finalFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")
        partFile.delete()

        onProgress(0f, "Downloading v${info.latestVersion}...")
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TubeForgeStudio-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!isAllowedUpdateUrl(resp.request.url.toString())) {
                    throw SecurityException("Update redirect pointed to an untrusted host.")
                }
                if (!resp.isSuccessful) {
                    throw IOException("APK download returned HTTP ${resp.code}.")
                }
                val body = resp.body ?: throw IOException("GitHub returned an empty APK body.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.assetSizeBytes ?: 0L
                val buf = ByteArray(128 * 1024)
                var copied = 0L
                var lastEmitMs = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            copied += read
                            val nowMs = System.currentTimeMillis()
                            if (totalBytes > 0L && nowMs - lastEmitMs >= 180L) {
                                lastEmitMs = nowMs
                                val pct = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.95f)
                                onProgress(pct, "Downloading v${info.latestVersion} (${(pct * 100f).toInt()}%)...")
                            }
                        }
                    }
                }
            }

            if (!partFile.isFile || partFile.length() < 1024L) {
                throw IOException("Downloaded APK was empty or incomplete.")
            }

            // Confirm ZIP/APK magic header ("PK")
            val header = ByteArray(2)
            partFile.inputStream().use { it.read(header) }
            if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
                throw IOException("Downloaded file is not a valid Android APK package.")
            }

            onProgress(0.97f, "Verifying APK integrity...")
            if (!info.assetSha256.isNullOrBlank()) {
                val actualSha = computeSha256(partFile)
                if (!actualSha.equals(info.assetSha256, ignoreCase = true)) {
                    throw IOException("APK checksum mismatch — download aborted for safety.")
                }
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.inputStream().use { input ->
                    FileOutputStream(finalFile).use { out -> input.copyTo(out) }
                }
                partFile.delete()
            }
            onProgress(1f, "Ready to install v${info.latestVersion}")
            finalFile
        } catch (exc: Exception) {
            partFile.delete()
            throw exc
        }
    }

    fun canInstallUnknownApps(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun installApk(apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun extractSha256(asset: JsonObject, releaseBody: String, assetName: String): String? {
        val digest = asset.str("digest")?.trim().orEmpty()
        if (digest.lowercase().startsWith("sha256:")) {
            val hex = digest.substringAfter(':').trim().lowercase()
            if (hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) {
                return hex
            }
        }
        val idx = releaseBody.lowercase().indexOf(assetName.lowercase())
        if (idx >= 0) {
            val end = (idx + 400).coerceAtMost(releaseBody.length)
            val snippet = releaseBody.substring(idx, end)
            SHA256_REGEX.find(snippet)?.groupValues?.get(1)?.lowercase()?.let { return it }
        }
        return null
    }

    private fun computeSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(256 * 1024)
        file.inputStream().use { input ->
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.long(key: String): Long? = this[key]?.jsonPrimitive?.longOrNull
}
