package io.github.kotaooka.lyricz.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(val keepScreenOn: Boolean = true, val translateByDefault: Boolean = false)

class SettingsStore(private val context: Context, scope: CoroutineScope) {
    private val keepScreenOnKey = booleanPreferencesKey("keep_screen_on")
    private val translateKey = booleanPreferencesKey("translate_by_default")

    val settings: StateFlow<Settings> = context.dataStore.data
        .map { Settings(keepScreenOn = it[keepScreenOnKey] ?: true, translateByDefault = it[translateKey] ?: false) }
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    val translateByDefault: StateFlow<Boolean> = settings
        .map { it.translateByDefault }
        .stateIn(scope, SharingStarted.Eagerly, false)

    suspend fun setKeepScreenOn(value: Boolean) {
        context.dataStore.edit { it[keepScreenOnKey] = value }
    }

    suspend fun setTranslateByDefault(value: Boolean) {
        context.dataStore.edit { it[translateKey] = value }
    }
}
