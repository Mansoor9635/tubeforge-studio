package com.tubeforge.studio.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Immutable

enum class PerformanceTier {
    ENTRY_LEVEL,
    MID_RANGE,
    HIGH_END,
}

/**
 * Hardware-aware performance profile tuning blur quality, background Python warmth,
 * network parallelism, IO buffers, and image cache sizes across entry-level to flagship phones.
 */
@Immutable
data class DevicePerformanceProfile(
    val tier: PerformanceTier,
    val totalRamMb: Long,
    val cpuCores: Int,
    val isPowerSave: Boolean,
    val usePersistentPythonDaemon: Boolean,
    val parallelRangeConnections: Int,
    val ytDlpConcurrentFragments: Int,
    val ioBufferBytes: Int,
    val ytDlpBufferArg: String,
    val coilMemoryPercent: Double,
    val coilDiskCacheMb: Long,
    val thumbDecodePx: Int,
    val glassBlurDp: Float,
    val allowShaderRefraction: Boolean,
) {
    companion object {
        @Volatile
        private var cached: DevicePerformanceProfile? = null

        fun get(context: Context): DevicePerformanceProfile {
            cached?.let { existing ->
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (existing.isPowerSave == (pm?.isPowerSaveMode == true)) return existing
            }
            return compute(context.applicationContext).also { cached = it }
        }

        private fun compute(context: Context): DevicePerformanceProfile {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            val totalRamMb = memInfo.totalMem / (1024L * 1024L)
            val isLowRam = am?.isLowRamDevice == true
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val powerSave = pm?.isPowerSaveMode == true
            val sdk = Build.VERSION.SDK_INT

            val tier = when {
                isLowRam || powerSave || totalRamMb in 1..3800L || cores <= 4 || sdk < Build.VERSION_CODES.S ->
                    PerformanceTier.ENTRY_LEVEL
                totalRamMb >= 6500L && cores >= 8 && sdk >= Build.VERSION_CODES.TIRAMISU ->
                    PerformanceTier.HIGH_END
                else ->
                    PerformanceTier.MID_RANGE
            }

            return when (tier) {
                PerformanceTier.HIGH_END -> DevicePerformanceProfile(
                    tier = tier,
                    totalRamMb = totalRamMb,
                    cpuCores = cores,
                    isPowerSave = powerSave,
                    usePersistentPythonDaemon = true,
                    parallelRangeConnections = 8,
                    ytDlpConcurrentFragments = 12,
                    ioBufferBytes = 512 * 1024,
                    ytDlpBufferArg = "512K",
                    coilMemoryPercent = 0.25,
                    coilDiskCacheMb = 128L,
                    thumbDecodePx = 480,
                    glassBlurDp = 28f,
                    allowShaderRefraction = true,
                )

                PerformanceTier.MID_RANGE -> DevicePerformanceProfile(
                    tier = tier,
                    totalRamMb = totalRamMb,
                    cpuCores = cores,
                    isPowerSave = powerSave,
                    usePersistentPythonDaemon = true,
                    parallelRangeConnections = 6,
                    ytDlpConcurrentFragments = 8,
                    ioBufferBytes = 256 * 1024,
                    ytDlpBufferArg = "256K",
                    coilMemoryPercent = 0.20,
                    coilDiskCacheMb = 96L,
                    thumbDecodePx = 360,
                    glassBlurDp = 18f,
                    allowShaderRefraction = false,
                )

                PerformanceTier.ENTRY_LEVEL -> DevicePerformanceProfile(
                    tier = tier,
                    totalRamMb = totalRamMb,
                    cpuCores = cores,
                    isPowerSave = powerSave,
                    usePersistentPythonDaemon = false,
                    parallelRangeConnections = 3,
                    ytDlpConcurrentFragments = 4,
                    ioBufferBytes = 64 * 1024,
                    ytDlpBufferArg = "64K",
                    coilMemoryPercent = 0.12,
                    coilDiskCacheMb = 48L,
                    thumbDecodePx = 240,
                    glassBlurDp = 0f,
                    allowShaderRefraction = false,
                )
            }
        }
    }
}
