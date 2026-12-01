package com.luminous.browser.ui.theme

/** Explicit monochrome appearance choices persisted in DataStore. */
internal enum class ThemeMode(val stored: String) {
    WHITE("White"),
    BLACK("Black");

    companion object {
        fun fromStored(value: String?): ThemeMode = when (value?.lowercase()) {
            "white", "light" -> WHITE
            "black", "dark" -> BLACK
            else -> WHITE
        }
    }
}
