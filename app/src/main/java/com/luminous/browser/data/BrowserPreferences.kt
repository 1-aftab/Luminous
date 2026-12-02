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
    val themeMode: String = "White",
    val dnsProvider: String = "cloudflare",
    val dnsVpnEnabled: Boolean = false,
    val consentAccepted: Boolean = false,
)

class BrowserPreferences(private val context: Context) {
    val settings = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            adBlocking = prefs[AD_BLOCKING] ?: true,
            trackerBlocking = prefs[TRACKER_BLOCKING] ?: true,
            searchEngine = prefs[SEARCH_ENGINE] ?: "DuckDuckGo",
            desktopMode = prefs[DESKTOP_MODE] ?: false,
            themeMode = prefs[THEME_MODE] ?: "White",
            dnsProvider = prefs[DNS_PROVIDER] ?: "cloudflare",
            dnsVpnEnabled = prefs[DNS_VPN_ENABLED] ?: false,
            consentAccepted = prefs[CONSENT_ACCEPTED] ?: false,
        )
    }

    suspend fun setAdBlocking(enabled: Boolean) { context.browserDataStore.edit { it[AD_BLOCKING] = enabled } }
    suspend fun setTrackerBlocking(enabled: Boolean) { context.browserDataStore.edit { it[TRACKER_BLOCKING] = enabled } }
    suspend fun setSearchEngine(engine: String) { context.browserDataStore.edit { it[SEARCH_ENGINE] = engine } }
    suspend fun setDesktopMode(enabled: Boolean) { context.browserDataStore.edit { it[DESKTOP_MODE] = enabled } }
    suspend fun setThemeMode(mode: String) { context.browserDataStore.edit { it[THEME_MODE] = mode } }
    suspend fun setDnsProvider(providerId: String) { context.browserDataStore.edit { it[DNS_PROVIDER] = providerId } }
    suspend fun setDnsVpnEnabled(enabled: Boolean) { context.browserDataStore.edit { it[DNS_VPN_ENABLED] = enabled } }
    suspend fun setConsentAccepted(accepted: Boolean) { context.browserDataStore.edit { it[CONSENT_ACCEPTED] = accepted } }

    companion object {
        private val AD_BLOCKING = booleanPreferencesKey("ad_blocking")
        private val TRACKER_BLOCKING = booleanPreferencesKey("tracker_blocking")
        private val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val DNS_PROVIDER = stringPreferencesKey("dns_provider")
        private val DNS_VPN_ENABLED = booleanPreferencesKey("dns_vpn_enabled")
        private val CONSENT_ACCEPTED = booleanPreferencesKey("consent_accepted")
    }
}
