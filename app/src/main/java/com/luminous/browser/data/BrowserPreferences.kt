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
    val desktopMode: Boolean = false
)

class BrowserPreferences(private val context: Context) {
    val settings = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            adBlocking = prefs[AD_BLOCKING] ?: true,
            trackerBlocking = prefs[TRACKER_BLOCKING] ?: true,
            searchEngine = prefs[SEARCH_ENGINE] ?: "DuckDuckGo",
            desktopMode = prefs[DESKTOP_MODE] ?: false
        )
    }

    suspend fun setAdBlocking(enabled: Boolean) { context.browserDataStore.edit { it[AD_BLOCKING] = enabled } }
    suspend fun setTrackerBlocking(enabled: Boolean) { context.browserDataStore.edit { it[TRACKER_BLOCKING] = enabled } }
    suspend fun setSearchEngine(engine: String) { context.browserDataStore.edit { it[SEARCH_ENGINE] = engine } }
    suspend fun setDesktopMode(enabled: Boolean) { context.browserDataStore.edit { it[DESKTOP_MODE] = enabled } }

    companion object {
        private val AD_BLOCKING = booleanPreferencesKey("ad_blocking")
        private val TRACKER_BLOCKING = booleanPreferencesKey("tracker_blocking")
        private val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
    }
}
