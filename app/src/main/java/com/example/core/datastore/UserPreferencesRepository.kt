package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.EnforcementMode
import com.example.core.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "invisible_locker_prefs",
)

data class UserPreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val preferredEnforcementMode: EnforcementMode = EnforcementMode.LAUNCHER_VAULT,
    val defaultTimerMinutes: Int = 60,
    val notificationsEnabled: Boolean = true,
    val acknowledgedLimitations: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PREFERRED_MODE = stringPreferencesKey("preferred_enforcement_mode")
        val DEFAULT_TIMER_MINUTES = intPreferencesKey("default_timer_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ACKNOWLEDGED_LIMITATIONS = booleanPreferencesKey("acknowledged_limitations")
    }

    val preferences: Flow<UserPreferences> = context.userPrefsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME]?.let { name ->
            ThemePreference.entries.firstOrNull { it.name == name }
        } ?: ThemePreference.SYSTEM

        val mode = prefs[Keys.PREFERRED_MODE]?.let { name ->
            EnforcementMode.entries.firstOrNull { it.name == name }
        } ?: EnforcementMode.LAUNCHER_VAULT

        UserPreferences(
            themePreference = theme,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            preferredEnforcementMode = mode,
            defaultTimerMinutes = (prefs[Keys.DEFAULT_TIMER_MINUTES] ?: 60).coerceIn(1, 1440),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            acknowledgedLimitations = prefs[Keys.ACKNOWLEDGED_LIMITATIONS] ?: false,
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.userPrefsDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean, acknowledgedLimitations: Boolean = completed) {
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
}
