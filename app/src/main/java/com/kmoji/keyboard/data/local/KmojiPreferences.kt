package com.kmoji.keyboard.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale

private val Context.kmojiPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kmoji_prefs"
)

data class KmojiPreferencesData(
    val themeMode: String = KmojiPreferences.DEFAULT_THEME_MODE,
    val imeDrawerHeightDp: Int = KmojiPreferences.DEFAULT_DRAWER_HEIGHT_DP,
    val horizontalMarginDp: Int = KmojiPreferences.DEFAULT_HORIZONTAL_MARGIN_DP,
    val autoReturnPreviousIme: Boolean = false,
    val enableClipboardMonitor: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val redmiChecklistAcknowledged: Boolean = false,
    val bundledSeedVersion: Int = 0
)

class KmojiPreferences(private val dataStore: DataStore<Preferences>) {

    val prefsFlow: Flow<KmojiPreferencesData> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            KmojiPreferencesData(
                themeMode = sanitizeThemeMode(prefs[KEY_THEME_MODE] ?: DEFAULT_THEME_MODE),
                imeDrawerHeightDp = (prefs[KEY_DRAWER_HEIGHT_DP] ?: DEFAULT_DRAWER_HEIGHT_DP)
                    .coerceIn(MIN_DRAWER_HEIGHT_DP, MAX_DRAWER_HEIGHT_DP),
                horizontalMarginDp = (prefs[KEY_HORIZONTAL_MARGIN_DP] ?: DEFAULT_HORIZONTAL_MARGIN_DP)
                    .coerceIn(MIN_HORIZONTAL_MARGIN_DP, MAX_HORIZONTAL_MARGIN_DP),
                autoReturnPreviousIme = prefs[KEY_AUTO_RETURN_PREVIOUS_IME] ?: false,
                enableClipboardMonitor = prefs[KEY_ENABLE_CLIPBOARD_MONITOR] ?: true,
                onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
                redmiChecklistAcknowledged = prefs[KEY_REDMI_CHECKLIST_ACKNOWLEDGED] ?: false,
                bundledSeedVersion = (prefs[KEY_BUNDLED_SEED_VERSION] ?: 0).coerceAtLeast(0)
            )
        }

    suspend fun setThemeMode(mode: String) {
        val sanitized = sanitizeThemeMode(mode)
        dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = sanitized }
    }

    suspend fun setDrawerHeightDp(dp: Int) {
        val clamped = dp.coerceIn(MIN_DRAWER_HEIGHT_DP, MAX_DRAWER_HEIGHT_DP)
        dataStore.edit { prefs -> prefs[KEY_DRAWER_HEIGHT_DP] = clamped }
    }

    suspend fun setHorizontalMarginDp(dp: Int) {
        val clamped = dp.coerceIn(MIN_HORIZONTAL_MARGIN_DP, MAX_HORIZONTAL_MARGIN_DP)
        dataStore.edit { prefs -> prefs[KEY_HORIZONTAL_MARGIN_DP] = clamped }
    }

    suspend fun setAutoReturnPreviousIme(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_AUTO_RETURN_PREVIOUS_IME] = enabled }
    }

    suspend fun setClipboardMonitorEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ENABLE_CLIPBOARD_MONITOR] = enabled }
    }

    suspend fun markOnboardingCompleted(done: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ONBOARDING_COMPLETED] = done }
    }

    suspend fun markRedmiChecklistAcknowledged(done: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_REDMI_CHECKLIST_ACKNOWLEDGED] = done }
    }

    suspend fun setBundledSeedVersion(version: Int) {
        val safeVersion = version.coerceAtLeast(0)
        dataStore.edit { prefs -> prefs[KEY_BUNDLED_SEED_VERSION] = safeVersion }
    }

    private fun sanitizeThemeMode(raw: String): String {
        val normalized = raw.trim().uppercase(Locale.ROOT)
        return if (normalized in ALLOWED_THEME_MODES) normalized else DEFAULT_THEME_MODE
    }

    companion object {
        const val DEFAULT_THEME_MODE = "SYSTEM"
        const val DEFAULT_DRAWER_HEIGHT_DP = 300
        const val MIN_DRAWER_HEIGHT_DP = 260
        const val MAX_DRAWER_HEIGHT_DP = 340
        const val DEFAULT_HORIZONTAL_MARGIN_DP = 3
        const val MIN_HORIZONTAL_MARGIN_DP = 0
        const val MAX_HORIZONTAL_MARGIN_DP = 12

        private val ALLOWED_THEME_MODES = setOf("SYSTEM", "LIGHT", "DARK")

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DRAWER_HEIGHT_DP = intPreferencesKey("ime_drawer_height_dp")
        private val KEY_HORIZONTAL_MARGIN_DP = intPreferencesKey("horizontal_margin_dp")
        private val KEY_AUTO_RETURN_PREVIOUS_IME = booleanPreferencesKey("auto_return_previous_ime")
        private val KEY_ENABLE_CLIPBOARD_MONITOR = booleanPreferencesKey("enable_clipboard_monitor")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_REDMI_CHECKLIST_ACKNOWLEDGED =
            booleanPreferencesKey("redmi_checklist_acknowledged")
        private val KEY_BUNDLED_SEED_VERSION = intPreferencesKey("bundled_seed_version")

        fun create(context: Context): KmojiPreferences {
            return KmojiPreferences(context.applicationContext.kmojiPrefsDataStore)
        }
    }
}
