package io.github.kotaooka.lyricz

import android.app.Application
import io.github.kotaooka.lyricz.lyrics.FileLyricsStore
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
import io.github.kotaooka.lyricz.update.ReleaseClient
import io.github.kotaooka.lyricz.update.UpdateChecker
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class LyriczApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val feed by lazy { NowPlayingSource(this) }
    val translationEngine by lazy { MlKitEngine() }
    val translator by lazy { LyricsTranslator(MlKitDetector(), translationEngine) }
    val settings by lazy { SettingsStore(this, appScope) }
    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
    private val userAgent = "Lyricz/${BuildConfig.VERSION_NAME} ($REPOSITORY_URL)"
    val updates by lazy {
        UpdateChecker(
            ReleaseClient("https://api.github.com/repos/kotaooka/lyricz/releases/latest".toHttpUrl(), http, userAgent),
            BuildConfig.VERSION_NAME,
        )
    }
    val repository by lazy {
        val client = LrclibClient(
            baseUrl = "https://lrclib.net/".toHttpUrl(),
            http = http,
            userAgent = userAgent,
        )
        LyricsRepository(
            source = VariantHooks.lyricsSource(client),
            store = FileLyricsStore(File(noBackupFilesDir, "lyrics")),
            search = VariantHooks.lyricsSearch(client),
            retryMissingBefore = runCatching { packageManager.getPackageInfo(packageName, 0).lastUpdateTime }.getOrDefault(0),
        )
    }

    val backups by lazy { io.github.kotaooka.lyricz.settings.BackupFiles(contentResolver, settings, repository) { android.provider.Settings.canDrawOverlays(this) } }
    val floating = io.github.kotaooka.lyricz.overlay.FloatingSwitch()
    val shared by lazy { io.github.kotaooka.lyricz.ui.SharedViewModels(kotlinx.coroutines.MainScope()) }

    override fun onCreate() {
        super.onCreate()
        settings
    }

    companion object {
        const val REPOSITORY_URL = "https://github.com/kotaooka/lyricz"
    }
}
