package com.luminous.browser.design

import com.luminous.browser.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

/** The appearance preference round-trips through its stored name and never throws on junk. */
class ThemeModeTest {

    @Test
    fun everyModeRoundTripsThroughItsStoredName() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromStored(mode.stored))
        }
    }

    @Test
    fun unknownOrMissingValuesFallBackToWhite() {
        assertEquals(ThemeMode.WHITE, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.WHITE, ThemeMode.fromStored(""))
        assertEquals(ThemeMode.WHITE, ThemeMode.fromStored("Sepia"))
        assertEquals(ThemeMode.WHITE, ThemeMode.fromStored("light"))
    }

    @Test
    fun storedNamesMatchThePersistedVocabulary() {
        assertEquals(listOf("White", "Black"), ThemeMode.entries.map { it.stored })
    }
}
