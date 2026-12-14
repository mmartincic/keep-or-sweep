package app.keeporsweep

import android.app.Application
import app.keeporsweep.data.ImmichApi
import app.keeporsweep.data.LocalStore
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

class KeepOrSweepApp : Application(), ImageLoaderFactory {
    lateinit var store: LocalStore
        private set

    override fun onCreate() {
        super.onCreate()
        store = LocalStore(this)
    }

    /** Coil loader that sends the Immich API key with every image request. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            ImmichApi.client.newBuilder().addInterceptor { chain ->
                val key = store.apiKey
                val req = chain.request()
                chain.proceed(if (key.isBlank()) req else req.newBuilder().header("x-api-key", key).build())
            }.build()
        }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.25).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(256L * 1024 * 1024).build() }
        .crossfade(true)
        .respectCacheHeaders(false)
        .build()
}
