package io.github.kotaooka.lyricz

import android.app.Application
import io.github.kotaooka.lyricz.lyrics.LrclibClient
import io.github.kotaooka.lyricz.lyrics.LyricsRepository
import io.github.kotaooka.lyricz.nowplaying.NowPlayingSource
import io.github.kotaooka.lyricz.settings.SettingsStore
import io.github.kotaooka.lyricz.translate.LyricsTranslator
import io.github.kotaooka.lyricz.translate.MlKitDetector
import io.github.kotaooka.lyricz.translate.MlKitEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class LyriczApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val feed by lazy { NowPlayingSource(this) }
    val translationEngine by lazy { MlKitEngine() }
    val translator by lazy { LyricsTranslator(MlKitDetector(), translationEngine) }
    val settings by lazy { SettingsStore(this, appScope) }
    val repository by lazy {
        val http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val client = LrclibClient(
            baseUrl = "https://lrclib.net/".toHttpUrl(),
            http = http,
            userAgent = "Lyricz/${BuildConfig.VERSION_NAME} ($REPOSITORY_URL)",
        )
        LyricsRepository(VariantHooks.lyricsSource(client))
    }

    override fun onCreate() {
        super.onCreate()
        settings
    }

    companion object {
        const val REPOSITORY_URL = "https://github.com/kotaooka/lyricz"
    }
}
