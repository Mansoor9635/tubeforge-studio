package com.tubeforge.studio.data

import android.content.Context
import android.os.StatFs
import com.tubeforge.studio.engine.LocalValidators
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
private data class StoredFileEntry(
    val record: MediaFileRecord,
    val storedName: String,
)

@Serializable
private data class PersistedStudioState(
    val files: List<StoredFileEntry> = emptyList(),
    val jobs: List<JobRecord> = emptyList(),
)

class LocalStorageStore(context: Context) {

    private val lock = Any()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    val baseDir: File = File(context.filesDir, "tubeforge").apply { mkdirs() }
    val uploadsDir: File = File(baseDir, "uploads").apply { mkdirs() }
    val downloadsDir: File = File(baseDir, "downloads").apply { mkdirs() }
    val convertedDir: File = File(baseDir, "converted").apply { mkdirs() }
    private val stateFile = File(baseDir, "state.json")

    private val files = linkedMapOf<String, StoredFileEntry>()
    private val jobs = linkedMapOf<String, JobRecord>()

    init {
        loadState()
    }

    private fun dirForSource(source: String): File = when (source) {
        "upload" -> uploadsDir
        "converted" -> convertedDir
        else -> downloadsDir
    }

    private fun loadState() {
        synchronized(lock) {
            if (!stateFile.isFile) return
            val parsed = runCatching {
                json.decodeFromString(PersistedStudioState.serializer(), stateFile.readText(Charsets.UTF_8))
            }.getOrNull() ?: return

            for (entry in parsed.files) {
                val f = File(dirForSource(entry.record.source), entry.storedName)
                if (f.isFile) {
                    files[entry.record.fileId] = entry
                }
            }
            for (job in parsed.jobs) {
                val fixed = if (!job.isTerminal) {
                    job.copy(
                        status = "failed",
                        stageLabel = "Interrupted",
                        error = "App closed before job completed.",
                    )
                } else {
                    job
                }
                jobs[fixed.jobId] = fixed
            }
        }
    }

    private fun saveStateLocked() {
        val payload = PersistedStudioState(
            files = files.values.toList(),
            jobs = jobs.values.toList(),
        )
        val tmp = File(baseDir, "state.json.tmp")
        tmp.writeText(json.encodeToString(payload), Charsets.UTF_8)
        if (!tmp.renameTo(stateFile)) {
            stateFile.writeText(json.encodeToString(payload), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun registerFile(
        actualFile: File,
        source: String,
        displayFilename: String,
        mimeType: String,
        probe: MediaProbeInfo? = null,
    ): MediaFileRecord {
        val fileId = UUID.randomUUID().toString().replace("-", "").take(12)
        val updatedProbe = probe?.copy(fileId = fileId, filename = displayFilename, source = source)
        val record = MediaFileRecord(
            fileId = fileId,
            filename = displayFilename,
            source = source,
            sizeBytes = actualFile.length(),
            createdAt = java.time.Instant.now().toString(),
            ext = actualFile.extension.lowercase(),
            mimeType = mimeType,
            probe = updatedProbe,
        )
        synchronized(lock) {
            files[fileId] = StoredFileEntry(record = record, storedName = actualFile.name)
            saveStateLocked()
        }
        return record
    }

    fun getFile(fileId: String): Pair<MediaFileRecord, File>? = synchronized(lock) {
        val entry = files[fileId] ?: return null
        val f = File(dirForSource(entry.record.source), entry.storedName)
        if (!f.isFile) {
            files.remove(fileId)
            saveStateLocked()
            return null
        }
        entry.record to f
    }

    fun updateFileProbe(fileId: String, probe: MediaProbeInfo): MediaFileRecord? = synchronized(lock) {
        val entry = files[fileId] ?: return null
        val updated = entry.record.copy(probe = probe.copy(fileId = fileId, filename = entry.record.filename, source = entry.record.source))
        files[fileId] = entry.copy(record = updated)
        saveStateLocked()
        updated
    }

    fun listFiles(): List<MediaFileRecord> = synchronized(lock) {
        val stale = mutableListOf<String>()
        val valid = mutableListOf<MediaFileRecord>()
        for ((id, entry) in files) {
            val f = File(dirForSource(entry.record.source), entry.storedName)
            if (f.isFile) valid.add(entry.record) else stale.add(id)
        }
        if (stale.isNotEmpty()) {
            stale.forEach { files.remove(it) }
            saveStateLocked()
        }
        valid.sortedByDescending { it.createdAt }
    }

    fun deleteFile(fileId: String): Boolean {
        val target: File?
        synchronized(lock) {
            val entry = files.remove(fileId) ?: return false
            target = File(dirForSource(entry.record.source), entry.storedName)
            saveStateLocked()
        }
        return target?.delete() ?: true
    }

    fun upsertJob(job: JobRecord, persist: Boolean = true) {
        synchronized(lock) {
            jobs[job.jobId] = job
            if (persist) {
                saveStateLocked()
            }
        }
    }

    fun getJob(jobId: String): JobRecord? = synchronized(lock) { jobs[jobId] }

    fun listJobs(): List<JobRecord> = synchronized(lock) {
        jobs.values.sortedByDescending { it.createdAt }
    }

    fun deleteJob(jobId: String): Boolean = synchronized(lock) {
        val existing = jobs[jobId] ?: return false
        if (!existing.isTerminal) return false
        jobs.remove(jobId)
        saveStateLocked()
        true
    }

    fun renameFile(fileId: String, newName: String): MediaFileRecord? = synchronized(lock) {
        val entry = files[fileId] ?: return null
        val ext = entry.record.ext.lowercase().ifBlank {
            entry.record.filename.substringAfterLast('.', "").lowercase()
        }
        val rawStem = if (ext.isNotBlank() && newName.lowercase().endsWith(".$ext")) {
            newName.dropLast(ext.length + 1)
        } else {
            newName
        }
        val safeStem = LocalValidators.sanitizeFilename(rawStem, fallback = "media")
        val updatedName = if (ext.isNotBlank()) "$safeStem.$ext" else safeStem
        val updatedProbe = entry.record.probe?.copy(filename = updatedName)
        val updated = entry.record.copy(filename = updatedName, probe = updatedProbe)
        files[fileId] = entry.copy(record = updated)
        saveStateLocked()
        updated
    }

    fun deviceStorageBytes(): Pair<Long, Long> = runCatching {
        val stat = StatFs(baseDir.absolutePath)
        stat.availableBytes to stat.totalBytes
    }.getOrDefault(0L to 0L)

    fun totalStorageBytes(): Long = synchronized(lock) {
        listOf(uploadsDir, downloadsDir, convertedDir).sumOf { dir ->
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }

    fun clearTempDirs() {
        downloadsDir.listFiles()?.filter { it.isDirectory && it.name.startsWith("_tmp_") }?.forEach {
            it.deleteRecursively()
        }
    }
}
