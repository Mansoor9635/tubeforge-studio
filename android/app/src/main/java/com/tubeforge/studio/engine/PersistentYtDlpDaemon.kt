package com.tubeforge.studio.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

/**
 * Keeps libpython.so + yt_dlp permanently warm in RAM over stdin/stdout NDJSON — matching
 * Windows server latency instead of paying a 4-7s cold Python zipimport on every pasted link.
 * Also strips unused bloat (automatic captions, heatmaps, storyboards) before crossing the pipe
 * and enables disk cache_dir so YouTube player/n-sig JS solutions are reused across calls.
 */
class PersistentYtDlpDaemon(private val context: Context) {

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var reader: BufferedReader? = null

    val cacheDir: File by lazy {
        File(context.cacheDir, "ytdlp_cache").apply { mkdirs() }
    }

    private fun workerScriptFile(): File = File(context.noBackupFilesDir, "tubeforge_yt_daemon.py")

    private fun ensureScript(): File {
        val script = workerScriptFile()
        val body = """
import contextlib
import json
import os
import sys
import time
import traceback

real_stdout = sys.stdout
sys.stdout = sys.stderr

ytdlp_path = sys.argv[1]
cache_dir = sys.argv[2]
qjs_path = sys.argv[3] if len(sys.argv) > 3 else ""

if ytdlp_path not in sys.path:
    sys.path.insert(0, ytdlp_path)

import yt_dlp

YTDLP_VER = getattr(getattr(yt_dlp, "version", None), "__version__", "unknown")

BASE_OPTS = {
    "quiet": True,
    "no_warnings": True,
    "no_color": True,
    "noprogress": True,
    "skip_download": True,
    "socket_timeout": 12,
    "extractor_retries": 2,
    "check_formats": False,
    "cachedir": cache_dir,
    "extractor_args": {"youtube": {"skip": ["translated_subs"]}},
}
HAS_QJS = bool(qjs_path and os.path.isfile(qjs_path))

def has_direct_video(info):
    if not isinstance(info, dict):
        return False
    for f in (info.get("formats") or []):
        vc = f.get("vcodec") or "none"
        url = f.get("url") or ""
        proto = f.get("protocol") or ""
        if vc != "none" and url.startswith("http") and proto in ("https", "http", "m3u8_native", "m3u8"):
            return True
    return False

def needs_qjs_retry(exc_msg):
    low = (exc_msg or "").lower()
    return any(k in low for k in (
        "n challenge",
        "signature",
        "requested format",
        "no video formats",
        "js runtime",
        "ejs",
    ))

def extract_with_opts(url, platform, use_qjs):
    opts = dict(BASE_OPTS)
    if platform in ("youtube", "web"):
        opts["noplaylist"] = True
    if platform != "youtube":
        opts.pop("extractor_args", None)
    if use_qjs and HAS_QJS:
        opts["js_runtimes"] = {"quickjs": {"path": qjs_path}}
    with contextlib.redirect_stdout(sys.stderr):
        with yt_dlp.YoutubeDL(opts) as ydl:
            return ydl.extract_info(url, download=False)

def slim_format(f):
    proto = f.get("protocol") or ""
    url = f.get("url") or ""
    # Strip manifest/storyboard noise; keep direct URL + headers for Kotlin parallel downloader
    headers = f.get("http_headers") if isinstance(f.get("http_headers"), dict) else {}
    return {
        "format_id": str(f.get("format_id") or ""),
        "ext": f.get("ext") or "",
        "height": f.get("height"),
        "width": f.get("width"),
        "fps": f.get("fps"),
        "abr": f.get("abr"),
        "vcodec": f.get("vcodec") or "none",
        "acodec": f.get("acodec") or "none",
        "filesize": f.get("filesize"),
        "filesize_approx": f.get("filesize_approx"),
        "format_note": f.get("format_note") or "",
        "protocol": proto,
        "url": url,
        "http_headers": headers,
    }

def slim_info(info, is_entry=False):
    if not isinstance(info, dict):
        return None
    entries = info.get("entries")
    out = {
        "id": info.get("id") or "",
        "title": info.get("title") or "",
        "uploader": info.get("uploader") or info.get("channel") or "",
        "channel": info.get("channel") or "",
        "duration": info.get("duration"),
        "duration_string": info.get("duration_string"),
        "view_count": info.get("view_count"),
        "like_count": info.get("like_count"),
        "upload_date": info.get("upload_date"),
        "thumbnail": info.get("thumbnail"),
        "webpage_url": info.get("webpage_url"),
        "description": (info.get("description") or "")[:360],
        "ext": info.get("ext"),
        "vcodec": info.get("vcodec"),
        "height": info.get("height"),
        "width": info.get("width"),
    }
    if not is_entry and entries:
        slim_entries = []
        for e in list(entries)[:20]:
            se = slim_info(e, is_entry=True)
            if se:
                slim_entries.append(se)
        out["entries"] = slim_entries
    fmts = info.get("formats") or []
    kept = []
    for f in fmts:
        ext = f.get("ext") or ""
        if ext == "mhtml":
            continue
        vc = f.get("vcodec") or "none"
        ac = f.get("acodec") or "none"
        if vc == "none" and ac == "none":
            continue
        kept.append(slim_format(f))
    out["formats"] = kept
    return out

real_stdout.write(json.dumps({"ready": True}) + "\n")
real_stdout.flush()

for line in sys.stdin:
    line = line.strip()
    if not line:
        continue
    try:
        req = json.loads(line)
        cmd = req.get("cmd")
        if cmd == "ping":
            real_stdout.write(json.dumps({"ok": True}) + "\n")
            real_stdout.flush()
            continue
        if cmd == "shutdown":
            break
        if cmd == "inspect":
            url = req["url"]
            platform = req.get("platform") or "youtube"
            t0 = time.monotonic()
            js_mode = "none"
            try:
                # Pass 1: zero-overhead fast path (matches Windows when no Deno/Node is installed!)
                info = extract_with_opts(url, platform, use_qjs=False)
                if platform == "youtube" and HAS_QJS and not has_direct_video(info):
                    js_mode = "quickjs_fallback"
                    info = extract_with_opts(url, platform, use_qjs=True)
            except Exception as first_exc:
                if platform == "youtube" and HAS_QJS and needs_qjs_retry(str(first_exc)):
                    js_mode = "quickjs_error_retry"
                    info = extract_with_opts(url, platform, use_qjs=True)
                else:
                    raise
            slim = slim_info(info)
            ms = int((time.monotonic() - t0) * 1000)
            real_stdout.write(json.dumps({"ok": True, "data": slim, "meta": {"ytdlp": YTDLP_VER, "js": js_mode, "ms": ms}}, default=str) + "\n")
            real_stdout.flush()
        else:
            real_stdout.write(json.dumps({"ok": False, "error": "Unknown command"}) + "\n")
            real_stdout.flush()
    except Exception as exc:
        real_stdout.write(json.dumps({"ok": False, "error": str(exc)}) + "\n")
        real_stdout.flush()
        """.trimIndent()
        if (!script.isFile || script.readText() != body) {
            script.writeText(body)
        }
        return script
    }

    private fun startLocked(): Boolean {
        val current = process
        if (current != null && current.isAlive) return true
        shutdownLocked()

        val nativeDir = context.applicationInfo.nativeLibraryDir
        val pythonBin = File(nativeDir, "libpython.so")
        val qjsBin = File(nativeDir, "libqjs.so")
        val baseDir = File(context.noBackupFilesDir, "youtubedl-android")
        val packagesDir = File(baseDir, "packages")
        val pythonHome = File(packagesDir, "python/usr")
        val pythonLib = File(pythonHome, "lib")
        val ffmpegLib = File(packagesDir, "ffmpeg/usr/lib")
        val ytdlpZip = File(baseDir, "yt-dlp/yt-dlp")

        if (!pythonBin.isFile || !pythonHome.isDirectory || !ytdlpZip.isFile) {
            return false
        }

        val script = ensureScript()
        val pb = ProcessBuilder(
            pythonBin.absolutePath,
            script.absolutePath,
            ytdlpZip.absolutePath,
            cacheDir.absolutePath,
            if (qjsBin.isFile) qjsBin.absolutePath else "",
        )
        val env = pb.environment()
        val existingLd = env["LD_LIBRARY_PATH"]
        env["LD_LIBRARY_PATH"] = listOfNotNull(
            pythonLib.absolutePath,
            ffmpegLib.takeIf { it.isDirectory }?.absolutePath,
            nativeDir,
            existingLd?.takeIf { it.isNotBlank() },
        ).joinToString(":")
        env["PYTHONHOME"] = pythonHome.absolutePath
        env["HOME"] = context.filesDir.absolutePath
        env["TMPDIR"] = context.cacheDir.absolutePath
        val certPem = File(pythonHome, "etc/tls/cert.pem")
        if (certPem.isFile) {
            env["SSL_CERT_FILE"] = certPem.absolutePath
        }
        pb.redirectErrorStream(false)

        return runCatching {
            val proc = pb.start()
            val bw = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
            val br = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8), 64 * 1024)
            val readyLine = br.readLine()
            if (readyLine == null || !readyLine.contains("\"ready\"")) {
                proc.destroyForcibly()
                return false
            }
            process = proc
            writer = bw
            reader = br
            true
        }.getOrDefault(false)
    }

    suspend fun warmUp() = withContext(Dispatchers.IO) {
        mutex.withLock { startLocked() }
    }

    /** Returns compact JsonObject metadata if daemon succeeded, or null to trigger fallback. */
    suspend fun inspect(url: String, platform: String): Result<JsonObject>? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!startLocked()) return@withContext null
            val bw = writer ?: return@withContext null
            val br = reader ?: return@withContext null
            val payload = buildJsonObject {
                put("cmd", "inspect")
                put("url", url)
                put("platform", platform)
            }.toString()

            return@withContext try {
                bw.write(payload)
                bw.newLine()
                bw.flush()
                val respLine = br.readLine() ?: run {
                    shutdownLocked()
                    return@withContext null
                }
                val root = json.parseToJsonElement(respLine) as? JsonObject ?: return@withContext null
                val ok = root["ok"]?.jsonPrimitive?.content == "true"
                if (ok) {
                    val data = root["data"] as? JsonObject ?: return@withContext null
                    val meta = root["meta"] as? JsonObject
                    if (meta != null) {
                        val ver = meta["ytdlp"]?.jsonPrimitive?.content ?: "?"
                        val js = meta["js"]?.jsonPrimitive?.content ?: "?"
                        val pyMs = meta["ms"]?.jsonPrimitive?.content ?: "?"
                        Log.i("TubeForgePerf", "Daemon meta ytdlp=$ver js=$js pyMs=${pyMs}ms")
                    }
                    Result.success(data)
                } else {
                    val err = root["error"]?.jsonPrimitive?.content ?: "Failed to inspect URL"
                    Result.failure(RuntimeException(err))
                }
            } catch (e: Exception) {
                Log.w("TubeForgePerf", "Daemon inspect fallback: ${e.message}")
                shutdownLocked()
                null
            }
        }
    }

    suspend fun restart() = withContext(Dispatchers.IO) {
        mutex.withLock { shutdownLocked() }
    }

    private fun shutdownLocked() {
        runCatching {
            writer?.write("{\"cmd\":\"shutdown\"}\n")
            writer?.flush()
        }
        runCatching { writer?.close() }
        runCatching { reader?.close() }
        process?.let { proc ->
            runCatching {
                if (!proc.waitFor(250, TimeUnit.MILLISECONDS)) {
                    proc.destroyForcibly()
                }
            }
        }
        writer = null
        reader = null
        process = null
    }
}
