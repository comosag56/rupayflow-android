package com.rupayflow.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rupayflow.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rupayflow_prefs")

data class UserPrefsState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val overlayEnabled: Boolean = true,
    val promptOnCredit: Boolean = true,
    val appLockEnabled: Boolean = false,
    val selfUpiIds: Set<String> = emptySet(),
    val onboardingDismissed: Boolean = false
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val PROMPT_ON_CREDIT = booleanPreferencesKey("prompt_on_credit")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val SELF_UPI_IDS = stringSetPreferencesKey("self_upi_ids")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val LAST_BUDGET_ALERT_KEYS = stringSetPreferencesKey("last_budget_alert_keys")
    }

    val state: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
            promptOnCredit = prefs[Keys.PROMPT_ON_CREDIT] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            selfUpiIds = prefs[Keys.SELF_UPI_IDS] ?: emptySet(),
            onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false
        )
    }

    suspend fun current(): UserPrefsState = state.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun setPromptOnCredit(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PROMPT_ON_CREDIT] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun addSelfUpiId(upiId: String) {
        val cleaned = upiId.trim().lowercase()
        if (cleaned.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SELF_UPI_IDS]?.toMutableSet() ?: mutableSetOf()
            current.add(cleaned)
            prefs[Keys.SELF_UPI_IDS] = current
        }
    }

    suspend fun removeSelfUpiId(upiId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SELF_UPI_IDS]?.toMutableSet() ?: mutableSetOf()
            current.remove(upiId.trim().lowercase())
            prefs[Keys.SELF_UPI_IDS] = current
        }
    }

    suspend fun replaceSelfUpiIds(upiIds: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELF_UPI_IDS] = upiIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DISMISSED] = dismissed }
    }

    suspend fun shouldSendBudgetAlert(alertKey: String): Boolean {
        val prefs = context.dataStore.data.first()
        val sent = prefs[Keys.LAST_BUDGET_ALERT_KEYS] ?: emptySet()
        return alertKey !in sent
    }

    suspend fun markBudgetAlertSent(alertKey: String) {
        context.dataStore.edit { prefs ->
            val updated = (prefs[Keys.LAST_BUDGET_ALERT_KEYS] ?: emptySet()).toMutableSet()
            updated.add(alertKey)
            prefs[Keys.LAST_BUDGET_ALERT_KEYS] = updated
        }
    }
}
