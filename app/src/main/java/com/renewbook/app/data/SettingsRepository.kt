package com.renewbook.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.renewbook.app.model.CleanupSettings
import com.renewbook.app.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "app_settings")

class SettingsRepository(private val context: Context) {

    private val themeKey = intPreferencesKey("theme_mode")
    private val expiredSubDaysKey = intPreferencesKey("cleanup_expired_sub_days")
    private val handledRecordDaysKey = intPreferencesKey("cleanup_handled_record_days")

    val themeMode: Flow<ThemeMode> = context.settingsStore.data.map { prefs ->
        ThemeMode.from(prefs[themeKey] ?: ThemeMode.SYSTEM.storageValue)
    }

    /** 两份天数各管各的：0 = 不自动清理 */
    val cleanup: Flow<CleanupSettings> = context.settingsStore.data.map { prefs ->
        CleanupSettings(
            expiredSubDays = prefs[expiredSubDaysKey] ?: 30,
            handledRecordDays = prefs[handledRecordDaysKey] ?: 90
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsStore.edit { prefs -> prefs[themeKey] = mode.storageValue }
    }

    suspend fun setCleanup(settings: CleanupSettings) {
        context.settingsStore.edit { prefs ->
            prefs[expiredSubDaysKey] = settings.expiredSubDays
            prefs[handledRecordDaysKey] = settings.handledRecordDays
        }
    }
}
