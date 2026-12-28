package com.beanjar.android

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.beanjar.android.data.Network

/**
 * Application singleton. Implements Coil's [ImageLoaderFactory] so every AsyncImage
 * (VM thumbnails, screenshots) rides the same OkHttp client — and therefore the same
 * session cookie jar — as the REST calls and the remote socket.
 */
class BeanjarApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient(Network.client)
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.12).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("beanjar_images"))
                    .maxSizePercent(0.01)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
}
