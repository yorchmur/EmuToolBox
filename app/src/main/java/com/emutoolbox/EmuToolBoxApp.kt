package com.emutoolbox

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dagger.hilt.android.HiltAndroidApp
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class EmuToolBoxApp : Application(), SingletonImageLoader.Factory {
    /**
     * Credential-free image loader for `media.retroachievements.org` icons and badges.
     * Uses its own OkHttp client and disk cache, never carrying GitHub or RetroAchievements credentials.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val mediaClient = OkHttpClient.Builder()
            .connectTimeout(MEDIA_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(MEDIA_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(MEDIA_TIMEOUT_SECONDS * 2, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "EmuToolBox/${BuildConfig.VERSION_NAME}")
                        .build(),
                )
            }
            .cache(Cache(File(cacheDir, RA_MEDIA_CACHE_DIR), RA_MEDIA_CACHE_BYTES))
            .build()
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { mediaClient }))
            }
            .build()
    }

    private companion object {
        const val RA_MEDIA_CACHE_DIR = "ra-media"
        const val RA_MEDIA_CACHE_BYTES = 20L * 1024 * 1024
        const val MEDIA_TIMEOUT_SECONDS = 15L
    }
}
