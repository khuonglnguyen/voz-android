package com.vozreader.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.vozreader.app.data.ai.AiClient
import com.vozreader.app.data.ai.AiSettings
import com.vozreader.app.data.local.AppDatabase
import com.vozreader.app.data.local.Settings
import com.vozreader.app.data.local.SummaryDatabase
import com.vozreader.app.data.media.ImageSaver
import com.vozreader.app.data.net.NetworkMonitor
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.data.repo.VozRepository
import com.vozreader.app.data.update.AppUpdater

class VozApp : Application(), SingletonImageLoader.Factory {

    lateinit var repository: VozRepository
        private set
    lateinit var settings: Settings
        private set
    lateinit var updater: AppUpdater
        private set
    lateinit var network: NetworkMonitor
        private set
    lateinit var imageSaver: ImageSaver
        private set

    lateinit var aiSettings: AiSettings
        private set
    val aiClient = AiClient()

    override fun onCreate() {
        super.onCreate()
        instance = this
        VozClient.init(this)
        settings = Settings(this)
        network = NetworkMonitor(this)
        val db = AppDatabase.create(this)
        repository = VozRepository(
            db.bookmarks(), db.history(), db.hiddenUsers(), db.pinnedForums(), db.blockedWords(), db.searchHistory(),
            db.following(), db.hiddenForums(), SummaryDatabase.create(this).summaries(),
        )
        updater = AppUpdater(this)
        imageSaver = ImageSaver(this)
        aiSettings = AiSettings(this)
    }

    // Coil dùng chung OkHttp (cùng User-Agent và cookie) để tải được ảnh qua proxy của voz.
    // Bỏ cache HTTP vì Coil đã có cache đĩa riêng, không thì mỗi ảnh có thể bị lưu hai lần.
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val http by lazy { VozClient.http.newBuilder().cache(null).build() }
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { http }))
                // Ảnh GIF động: dùng decoder của hệ thống.
                add(AnimatedImageDecoder.Factory())
            }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("images"))
                    .maxSizeBytes(250L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    companion object {
        lateinit var instance: VozApp
            private set
    }
}
