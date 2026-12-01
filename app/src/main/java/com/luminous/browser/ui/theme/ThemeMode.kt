package com.luminous.browser.ui.theme

/**
 * The user's appearance preference.
 *
 * Stored in DataStore as [stored] so the persisted value stays readable and forward-compatible;
 * anything unknown (including a future value read by an older build) resolves to [SYSTEM].
 */
internal enum class ThemeMode(val stored: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System");

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.stored == value } ?: SYSTEM
    }
}
