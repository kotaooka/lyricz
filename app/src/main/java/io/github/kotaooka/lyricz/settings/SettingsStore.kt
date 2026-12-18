package io.github.kotaooka.lyricz.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.kotaooka.lyricz.ui.SeekMemory
import io.github.kotaooka.lyricz.ui.LyricsTextSize
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    val keepScreenOn: Boolean = true,
    val translateByDefault: Boolean = false,
    val autoUpdateCheck: Boolean = true,
    val lastUpdateCheck: Long = 0,
    val dismissedUpdate: String? = null,
    val seekBlocked: Set<String> = emptySet(),
    val textSize: LyricsTextSize = LyricsTextSize.Standard,
    val romanize: Boolean = true,
    val tileOpensFloating: Boolean = false,
    val floatOnLeave: Boolean = false,
)

class SettingsStore(private val context: Context, scope: CoroutineScope) : SeekMemory {
    private val keepScreenOnKey = booleanPreferencesKey("keep_screen_on")
    private val translateKey = booleanPreferencesKey("translate_by_default")
    private val autoUpdateKey = booleanPreferencesKey("auto_update_check")
    private val lastUpdateKey = longPreferencesKey("last_update_check")
    private val dismissedUpdateKey = stringPreferencesKey("dismissed_update")
    private val seekBlockedKey = stringSetPreferencesKey("seek_blocked")
    private val textSizeKey = stringPreferencesKey("text_size")
    private val romanizeKey = booleanPreferencesKey("romanize")
    private val tileFloatingKey = booleanPreferencesKey("tile_opens_floating")
    private val floatOnLeaveKey = booleanPreferencesKey("float_on_leave")

    val settings: StateFlow<Settings> = context.dataStore.data
        .map(::toSettings)
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    private fun toSettings(prefs: androidx.datastore.preferences.core.Preferences) = Settings(
        keepScreenOn = prefs[keepScreenOnKey] ?: true,
        translateByDefault = prefs[translateKey] ?: false,
        autoUpdateCheck = prefs[autoUpdateKey] ?: true,
        lastUpdateCheck = prefs[lastUpdateKey] ?: 0,
        dismissedUpdate = prefs[dismissedUpdateKey],
        seekBlocked = prefs[seekBlockedKey] ?: emptySet(),
        textSize = LyricsTextSize.of(prefs[textSizeKey]),
        romanize = prefs[romanizeKey] ?: true,
        tileOpensFloating = prefs[tileFloatingKey] ?: false,
        floatOnLeave = prefs[floatOnLeaveKey] ?: false,
    )

    suspend fun load(): Settings = toSettings(context.dataStore.data.first())

    val translateByDefault: Flow<Boolean> = context.dataStore.data
        .map { it[translateKey] ?: false }

    suspend fun setKeepScreenOn(value: Boolean) {
        context.dataStore.edit { it[keepScreenOnKey] = value }
    }

    suspend fun setTranslateByDefault(value: Boolean) {
        context.dataStore.edit { it[translateKey] = value }
    }

    suspend fun setAutoUpdateCheck(value: Boolean) {
        context.dataStore.edit { it[autoUpdateKey] = value }
    }

    suspend fun setLastUpdateCheck(value: Long) {
        context.dataStore.edit { it[lastUpdateKey] = value }
    }

    override val blocked: Flow<Set<String>> = context.dataStore.data.map { it[seekBlockedKey] ?: emptySet() }

    override suspend fun block(packageName: String) {
        context.dataStore.edit { it[seekBlockedKey] = (it[seekBlockedKey] ?: emptySet()) + packageName }
    }

    suspend fun setTextSize(value: LyricsTextSize) {
        context.dataStore.edit { it[textSizeKey] = value.key }
    }

    suspend fun setRomanize(value: Boolean) {
        context.dataStore.edit { it[romanizeKey] = value }
    }

    suspend fun setFloatOnLeave(value: Boolean) {
        context.dataStore.edit { it[floatOnLeaveKey] = value }
    }

    suspend fun setTileOpensFloating(value: Boolean) {
        context.dataStore.edit { it[tileFloatingKey] = value }
    }

    suspend fun backupSettings(): BackupSettings = load().let {
        BackupSettings(it.keepScreenOn, it.translateByDefault, it.autoUpdateCheck, it.textSize, it.romanize, it.seekBlocked, it.tileOpensFloating, it.floatOnLeave)
    }

    suspend fun restore(value: BackupSettings, canFloat: Boolean) {
        context.dataStore.edit {
            it[keepScreenOnKey] = value.keepScreenOn
            it[translateKey] = value.translateByDefault
            it[autoUpdateKey] = value.autoUpdateCheck
            it[textSizeKey] = value.textSize.key
            it[romanizeKey] = value.romanize
            it[seekBlockedKey] = value.mergedSeekBlocked(it[seekBlockedKey].orEmpty())
            it[tileFloatingKey] = value.tileOpensFloating
            it[floatOnLeaveKey] = value.floatOnLeave && canFloat
        }
    }

    suspend fun clearSeekBlocked() {
        context.dataStore.edit { it.remove(seekBlockedKey) }
    }

    suspend fun setDismissedUpdate(version: String) {
        context.dataStore.edit { it[dismissedUpdateKey] = version }
    }
}
