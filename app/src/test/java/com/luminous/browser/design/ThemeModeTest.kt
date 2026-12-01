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
    fun unknownOrMissingValuesFallBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("Sepia"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("light"))
    }

    @Test
    fun storedNamesMatchThePersistedVocabulary() {
        assertEquals(listOf("Light", "Dark", "System"), ThemeMode.entries.map { it.stored })
    }
}
