package com.tubeforge.studio

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.tubeforge.studio.engine.DevicePerformanceProfile
import com.tubeforge.studio.service.DownloadCoordinator
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class TubeForgeApp : Application(), ImageLoaderFactory {
    lateinit var sharedHttpClient: OkHttpClient
        private set
    lateinit var coordinator: DownloadCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        val profile = DevicePerformanceProfile.get(this)
        val dispatcher = Dispatcher().apply {
            maxRequests = 48
            maxRequestsPerHost = (profile.parallelRangeConnections * 2).coerceAtLeast(10)
        }
        sharedHttpClient = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
        coordinator = DownloadCoordinator(this)
    }

    override fun newImageLoader(): ImageLoader {
        val profile = DevicePerformanceProfile.get(this)
        return ImageLoader.Builder(this)
            .okHttpClient(sharedHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(profile.coilMemoryPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(profile.coilDiskCacheMb * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .crossfade(profile.tier != com.tubeforge.studio.engine.PerformanceTier.ENTRY_LEVEL)
            .respectCacheHeaders(false)
            .build()
    }
}
