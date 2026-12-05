package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppLanguage
import com.example.core.model.EnforcementMode
import com.example.core.model.LauncherMode
import com.example.core.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "invisible_locker_prefs",
)

data class UserPreferences(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val launcherMode: LauncherMode = LauncherMode.EXISTING_LAUNCHER,
    val onboardingCompleted: Boolean = false,
    val preferredEnforcementMode: EnforcementMode = EnforcementMode.ACCESSIBILITY_BLOCK,
    val defaultTimerMinutes: Int = 60,
    val notificationsEnabled: Boolean = true,
    val acknowledgedLimitations: Boolean = false,
    val lastDonatePromptEpochMillis: Long = 0L,
)

class UserPreferencesRepository(private val context: Context) {
    private val syncPrefs = context.getSharedPreferences("invisible_locker_onboarding_sync", Context.MODE_PRIVATE)

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val LANGUAGE = stringPreferencesKey("app_language")
        val LAUNCHER_MODE = stringPreferencesKey("launcher_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PREFERRED_MODE = stringPreferencesKey("preferred_enforcement_mode")
        val DEFAULT_TIMER_MINUTES = intPreferencesKey("default_timer_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ACKNOWLEDGED_LIMITATIONS = booleanPreferencesKey("acknowledged_limitations")
        val LAST_DONATE_PROMPT_EPOCH = longPreferencesKey("last_donate_prompt_epoch")
    }

    fun initialPreferencesSync(): UserPreferences {
        val syncDone = syncPrefs.getBoolean("onboarding_completed", false)
        return UserPreferences(
            onboardingCompleted = syncDone,
            acknowledgedLimitations = syncDone,
        )
    }

    val preferences: Flow<UserPreferences> = context.userPrefsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME]?.let { name ->
            ThemePreference.entries.firstOrNull { it.name == name }
        } ?: ThemePreference.DARK

        val language = prefs[Keys.LANGUAGE]?.let { name ->
            AppLanguage.entries.firstOrNull { it.name == name }
        } ?: AppLanguage.ENGLISH

        val launcherMode = prefs[Keys.LAUNCHER_MODE]?.let { name ->
            LauncherMode.entries.firstOrNull { it.name == name }
        } ?: LauncherMode.EXISTING_LAUNCHER

        val mode = EnforcementMode.fromPersisted(prefs[Keys.PREFERRED_MODE])
        val dsCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        val syncCompleted = syncPrefs.getBoolean("onboarding_completed", false)
        val effectiveCompleted = dsCompleted || syncCompleted
        if (dsCompleted && !syncCompleted) {
            syncPrefs.edit().putBoolean("onboarding_completed", true).apply()
        }

        UserPreferences(
            themePreference = theme,
            language = language,
            launcherMode = launcherMode,
            onboardingCompleted = effectiveCompleted,
            preferredEnforcementMode = mode,
            defaultTimerMinutes = (prefs[Keys.DEFAULT_TIMER_MINUTES] ?: 60).coerceIn(1, 1440),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            acknowledgedLimitations = (prefs[Keys.ACKNOWLEDGED_LIMITATIONS] ?: false) || effectiveCompleted,
            lastDonatePromptEpochMillis = prefs[Keys.LAST_DONATE_PROMPT_EPOCH] ?: 0L,
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.userPrefsDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.userPrefsDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setLauncherMode(launcherMode: LauncherMode) {
        context.userPrefsDataStore.edit {
            it[Keys.LAUNCHER_MODE] = launcherMode.name
            it[Keys.PREFERRED_MODE] = when (launcherMode) {
                LauncherMode.EXISTING_LAUNCHER -> EnforcementMode.ACCESSIBILITY_BLOCK.name
                LauncherMode.INVISIBLE_LAUNCHER -> EnforcementMode.LAUNCHER_AND_ACCESSIBILITY.name
            }
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean, acknowledgedLimitations: Boolean = completed) {
        syncPrefs.edit().putBoolean("onboarding_completed", completed).commit()
        context.userPrefsDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
            it[Keys.ACKNOWLEDGED_LIMITATIONS] = acknowledgedLimitations
        }
    }

    suspend fun setPreferredEnforcementMode(mode: EnforcementMode) {
        context.userPrefsDataStore.edit { it[Keys.PREFERRED_MODE] = mode.name }
    }

    suspend fun setDefaultTimerMinutes(minutes: Int) {
        context.userPrefsDataStore.edit { it[Keys.DEFAULT_TIMER_MINUTES] = minutes.coerceIn(1, 1440) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setLastDonatePromptEpochMillis(epochMillis: Long) {
        context.userPrefsDataStore.edit { it[Keys.LAST_DONATE_PROMPT_EPOCH] = epochMillis }
    }
}
