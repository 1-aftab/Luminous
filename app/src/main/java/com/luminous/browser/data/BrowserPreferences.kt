package com.luminous.browser.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.browserDataStore by preferencesDataStore(name = "browser_preferences")

data class BrowserSettings(
    val adBlocking: Boolean = true,
    val trackerBlocking: Boolean = true,
    val searchEngine: String = "DuckDuckGo",
    val desktopMode: Boolean = false,
    val themeMode: String = "System",
    val consentAccepted: Boolean = false,
    val tutorialCompleted: Boolean = false
)

class BrowserPreferences(private val context: Context) {
    val settings = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            adBlocking = prefs[AD_BLOCKING] ?: true,
            trackerBlocking = prefs[TRACKER_BLOCKING] ?: true,
            searchEngine = prefs[SEARCH_ENGINE] ?: "DuckDuckGo",
            desktopMode = prefs[DESKTOP_MODE] ?: false,
            themeMode = prefs[THEME_MODE] ?: "System",
            consentAccepted = prefs[CONSENT_ACCEPTED] ?: false,
            tutorialCompleted = prefs[TUTORIAL_COMPLETED] ?: false
        )
    }

    suspend fun setAdBlocking(enabled: Boolean) { context.browserDataStore.edit { it[AD_BLOCKING] = enabled } }
    suspend fun setTrackerBlocking(enabled: Boolean) { context.browserDataStore.edit { it[TRACKER_BLOCKING] = enabled } }
    suspend fun setSearchEngine(engine: String) { context.browserDataStore.edit { it[SEARCH_ENGINE] = engine } }
    suspend fun setDesktopMode(enabled: Boolean) { context.browserDataStore.edit { it[DESKTOP_MODE] = enabled } }
    suspend fun setThemeMode(mode: String) { context.browserDataStore.edit { it[THEME_MODE] = mode } }
    suspend fun setConsentAccepted(accepted: Boolean) { context.browserDataStore.edit { it[CONSENT_ACCEPTED] = accepted } }
    suspend fun setTutorialCompleted(completed: Boolean) { context.browserDataStore.edit { it[TUTORIAL_COMPLETED] = completed } }

    companion object {
        private val AD_BLOCKING = booleanPreferencesKey("ad_blocking")
        private val TRACKER_BLOCKING = booleanPreferencesKey("tracker_blocking")
        private val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val CONSENT_ACCEPTED = booleanPreferencesKey("consent_accepted")
        private val TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
    }
}
