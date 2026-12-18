package io.github.kotaooka.lyricz

import io.github.kotaooka.lyricz.tile.LyricsTileService
import io.github.kotaooka.lyricz.update.UpdateState
import io.github.kotaooka.lyricz.ui.UpdateBanner
import io.github.kotaooka.lyricz.translate.TranslationTarget
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kotaooka.lyricz.overlay.FloatingSwitch
import io.github.kotaooka.lyricz.overlay.OverlayService
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.kotaooka.lyricz.ui.LyricsScreen
import io.github.kotaooka.lyricz.ui.LyricsViewModel
import io.github.kotaooka.lyricz.ui.PermissionScreen
import io.github.kotaooka.lyricz.ui.Screen
import io.github.kotaooka.lyricz.ui.SettingsScreen
import io.github.kotaooka.lyricz.ui.theme.LyriczTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class MainActivity : ComponentActivity() {
    private val settingsRequested = mutableStateOf(false)

    override fun onDestroy() {
        (application as LyriczApp).shared.release()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) settingsRequested.value = intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)
        enableEdgeToEdge()
        val app = application as LyriczApp
        app.shared.acquire()
        setContent {
            LyriczTheme {
                val vm: LyricsViewModel = viewModel(viewModelStoreOwner = app.shared, factory = lyricsViewModelFactory(app))
                val state by vm.state.collectAsStateWithLifecycle()
                val settings by app.settings.settings.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(settingsRequested.value) {
                    if (settingsRequested.value) {
                        showSettings = true
                        settingsRequested.value = false
                    }
                }
                LaunchedEffect(Unit) { vm.checkTranslationTarget() }
                val update by app.updates.state.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) {
                    val saved = app.settings.load()
                    app.updates.autoCheck(saved.autoUpdateCheck, saved.lastUpdateCheck, app.settings::setLastUpdateCheck)
                }
                val banner = (update as? UpdateState.Available)?.release?.takeIf { it.version != settings.dismissedUpdate }
                KeepScreenOn(settings.keepScreenOn && state.screen == Screen.Track && !showSettings)
                when {
                    showSettings -> {
                        BackHandler { showSettings = false }
                        SettingsScreen(
                            settings = settings,
                            versionName = BuildConfig.VERSION_NAME,
                            onBack = { showSettings = false },
                            onKeepScreenOn = { app.appScope.launch { app.settings.setKeepScreenOn(it) } },
                            onTranslateByDefault = { app.appScope.launch { app.settings.setTranslateByDefault(it) } },
                            update = update,
                            onAutoUpdateCheck = { app.appScope.launch { app.settings.setAutoUpdateCheck(it) } },
                            onCheckUpdate = { app.appScope.launch { app.updates.check(app.settings::setLastUpdateCheck) } },
                            onDeleteModels = {
                                app.appScope.launch { app.translationEngine.deleteModels() }
                                Toast.makeText(this, R.string.models_deleted, Toast.LENGTH_SHORT).show()
                            },
                            onClearSeekBlocked = { app.appScope.launch { app.settings.clearSeekBlocked() } },
                            onTextSize = { app.appScope.launch { app.settings.setTextSize(it) } },
                            onRomanize = { app.appScope.launch { app.settings.setRomanize(it) } },
                            onFloatOnLeave = { app.appScope.launch { app.settings.setFloatOnLeave(it) } },
                            onTileFloating = {
                                app.appScope.launch {
                                    app.settings.setTileOpensFloating(it)
                                    LyricsTileService.refresh(app)
                                }
                            },
                            onExport = { uri -> app.appScope.launch { app.showBackupOutcome(app.backups.export(uri)) } },
                            onImport = { uri ->
                                app.appScope.launch {
                                    val outcome = app.backups.import(uri)
                                    if (outcome is io.github.kotaooka.lyricz.settings.BackupFiles.Outcome.Imported) {
                                        withContext(Dispatchers.Main) { vm.reload() }
                                        io.github.kotaooka.lyricz.tile.LyricsTileService.refresh(app)
                                    }
                                    app.showBackupOutcome(outcome)
                                }
                            },
                        )
                    }
                    state.screen == Screen.NeedsAccess -> PermissionScreen()
                    else -> LyricsScreen(
                        state = state,
                        onRetry = vm::retry,
                        onToggleTranslation = vm::toggleTranslation,
                        onToggleSync = vm::toggleSync,
                        onControl = vm::control,
                        onSeek = vm::seekTo,
                        onSeekLine = vm::seekToLine,
                        onShiftOffset = vm::shiftOffset,
                        onResetOffset = vm::resetOffset,
                        onOpenSearch = vm::openSearch,
                        onSearch = vm::search,
                        onChoose = vm::choose,
                        onCloseSearch = vm::closeSearch,
                        onClearNotice = vm::clearNotice,
                        textSize = settings.textSize,
                        romanize = settings.romanize,
                        onFloatingStarted = { moveTaskToBack(true) },
                        onOpenSettings = { showSettings = true },
                        banner = banner?.let { release ->
                            {
                                UpdateBanner(
                                    release = release,
                                    onDismiss = { app.appScope.launch { app.settings.setDismissedUpdate(release.version) } },
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) settingsRequested.value = true
    }

    override fun onStart() {
        super.onStart()
        (application as LyriczApp).floating.screenShown()
    }

    override fun onStop() {
        (application as LyriczApp).floating.screenHidden()
        super.onStop()
    }

    override fun onPause() {
        val app = application as LyriczApp
        if (app.floating.leaving(!OverlayService.running.value && startsFloating(app))) OverlayService.startOnLeave(this)
        super.onPause()
    }

    private fun startsFloating(app: LyriczApp): Boolean {
        val state = ViewModelProvider(app.shared, lyricsViewModelFactory(app))[LyricsViewModel::class.java].state.value
        return FloatingSwitch.startsOnLeave(
            enabled = app.settings.settings.value.floatOnLeave,
            canDraw = Settings.canDrawOverlays(this),
            hasTrack = state.screen == Screen.Track && state.track != null,
            screenOn = getSystemService(PowerManager::class.java).isInteractive,
            rotating = isChangingConfigurations,
        )
    }

    override fun onResume() {
        super.onResume()
        val app = application as LyriczApp
        if (app.floating.returned()) OverlayService.stop(this)
        app.feed.refresh()
    }
}

private suspend fun LyriczApp.showBackupOutcome(outcome: io.github.kotaooka.lyricz.settings.BackupFiles.Outcome) {
    val text = when (outcome) {
        is io.github.kotaooka.lyricz.settings.BackupFiles.Outcome.Exported -> getString(R.string.backup_exported, outcome.tracks) +
            if (outcome.skipped > 0) "\n" + getString(R.string.backup_skipped, outcome.skipped) else ""
        is io.github.kotaooka.lyricz.settings.BackupFiles.Outcome.Imported -> getString(R.string.backup_imported, outcome.tracks)
        io.github.kotaooka.lyricz.settings.BackupFiles.Outcome.TooNew -> getString(R.string.backup_too_new)
        io.github.kotaooka.lyricz.settings.BackupFiles.Outcome.Unreadable -> getString(R.string.backup_unreadable)
        io.github.kotaooka.lyricz.settings.BackupFiles.Outcome.Failed -> getString(R.string.backup_failed)
    }
    withContext(Dispatchers.Main) { Toast.makeText(this@showBackupOutcome, text, Toast.LENGTH_LONG).show() }
}

const val EXTRA_OPEN_SETTINGS = "io.github.kotaooka.lyricz.OPEN_SETTINGS"

fun lyricsViewModelFactory(app: LyriczApp) = viewModelFactory {
    initializer {
        LyricsViewModel(
            feed = app.feed,
            repository = app.repository,
            translator = app.translator,
            translateByDefault = app.settings.translateByDefault,
            translationTarget = { TranslationTarget.of(java.util.Locale.getDefault()) },
            seekMemory = app.settings,
        )
    }
}

@Composable
fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}
