package com.codegrid.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 应用设置。使用 DataStore Preferences 持久化，纯本地。
 */
class AppSettings(private val context: Context) {

    companion object {
        private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "codegrid_settings")
        private val KEY_LOW_STOCK = intPreferencesKey("low_stock_threshold")
        private val KEY_SOUND = booleanPreferencesKey("sound_enabled")
        private val KEY_VIBRATE = booleanPreferencesKey("vibrate_enabled")
        private val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_GLASS_TRANSPARENCY = intPreferencesKey("glass_transparency")

        const val DEFAULT_LOW_STOCK_THRESHOLD = 3
        const val DEFAULT_GRID_COLUMNS = 2
        const val DEFAULT_GLASS_TRANSPARENCY = 30
        const val MIN_GLASS_TRANSPARENCY = 0
        const val MAX_GLASS_TRANSPARENCY = 80
    }

    private val store get() = context.dataStore

    val lowStockThreshold: Flow<Int> = store.data.map { it[KEY_LOW_STOCK] ?: DEFAULT_LOW_STOCK_THRESHOLD }
    val soundEnabled: Flow<Boolean> = store.data.map { it[KEY_SOUND] ?: true }
    val vibrateEnabled: Flow<Boolean> = store.data.map { it[KEY_VIBRATE] ?: true }
    val gridColumns: Flow<Int> = store.data.map {
        (it[KEY_GRID_COLUMNS] ?: DEFAULT_GRID_COLUMNS).coerceIn(2, 3)
    }
    val themeMode: Flow<ThemeMode> = store.data.map {
        ThemeMode.fromKey(it[KEY_THEME_MODE])
    }
    val glassTransparency: Flow<Int> = store.data.map { prefs ->
        (prefs[KEY_GLASS_TRANSPARENCY] ?: DEFAULT_GLASS_TRANSPARENCY)
            .coerceIn(MIN_GLASS_TRANSPARENCY, MAX_GLASS_TRANSPARENCY)
    }

    suspend fun setLowStockThreshold(value: Int) {
        store.edit { it[KEY_LOW_STOCK] = value.coerceAtLeast(0) }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        store.edit { it[KEY_SOUND] = enabled }
    }

    suspend fun setVibrateEnabled(enabled: Boolean) {
        store.edit { it[KEY_VIBRATE] = enabled }
    }

    suspend fun setGridColumns(columns: Int) {
        store.edit { it[KEY_GRID_COLUMNS] = columns.coerceIn(2, 3) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY_THEME_MODE] = mode.key }
    }

    suspend fun setGlassTransparency(percent: Int) {
        store.edit {
            it[KEY_GLASS_TRANSPARENCY] = percent.coerceIn(MIN_GLASS_TRANSPARENCY, MAX_GLASS_TRANSPARENCY)
        }
    }
}
