package com.smartnotebook.student.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_notebook_settings")

enum class ThemeMode { LIGHT, DARK, AUTO }
enum class AppLanguage(val code: String) { ARABIC("ar"), ENGLISH("en") }

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.ARABIC,
    val palmRejectionEnabled: Boolean = true,
    val pressureSensitivityEnabled: Boolean = true,
    val stylusSideButtonEraser: Boolean = true,
    val defaultPenColor: Long = 0xFF1E293B,
    val defaultPenSize: Float = 4f,
    val appLockEnabled: Boolean = false,
    val appPinCode: String = "",
    val totalStudyMinutes: Long = 0L
)

// حفظ واسترجاع إعدادات التطبيق عبر Jetpack DataStore
@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE = stringPreferencesKey("language")
        val PALM_REJECTION = booleanPreferencesKey("palm_rejection")
        val PRESSURE_SENSITIVITY = booleanPreferencesKey("pressure_sensitivity")
        val STYLUS_BUTTON_ERASER = booleanPreferencesKey("stylus_button_eraser")
        val DEFAULT_PEN_COLOR = longPreferencesKey("default_pen_color")
        val DEFAULT_PEN_SIZE = floatPreferencesKey("default_pen_size")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_PIN_CODE = stringPreferencesKey("app_pin_code")
        val STUDY_MINUTES = longPreferencesKey("study_minutes")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.LIGHT,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            language = prefs[Keys.LANGUAGE]?.let {
                AppLanguage.entries.firstOrNull { lang -> lang.code == it }
            } ?: AppLanguage.ARABIC,
            palmRejectionEnabled = prefs[Keys.PALM_REJECTION] ?: true,
            pressureSensitivityEnabled = prefs[Keys.PRESSURE_SENSITIVITY] ?: true,
            stylusSideButtonEraser = prefs[Keys.STYLUS_BUTTON_ERASER] ?: true,
            defaultPenColor = prefs[Keys.DEFAULT_PEN_COLOR] ?: 0xFF1E293B,
            defaultPenSize = prefs[Keys.DEFAULT_PEN_SIZE] ?: 4f,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appPinCode = prefs[Keys.APP_PIN_CODE] ?: "",
            totalStudyMinutes = prefs[Keys.STUDY_MINUTES] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setPalmRejection(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PALM_REJECTION] = enabled }
    }

    suspend fun setPressureSensitivity(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PRESSURE_SENSITIVITY] = enabled }
    }

    suspend fun setStylusButtonEraser(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.STYLUS_BUTTON_ERASER] = enabled }
    }

    suspend fun setAppLock(enabled: Boolean, pin: String = "") {
        context.settingsDataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = enabled
            if (pin.isNotEmpty()) it[Keys.APP_PIN_CODE] = pin
        }
    }

    suspend fun addStudyMinutes(minutes: Long) {
        context.settingsDataStore.edit {
            val current = it[Keys.STUDY_MINUTES] ?: 0L
            it[Keys.STUDY_MINUTES] = current + minutes
        }
    }
}
