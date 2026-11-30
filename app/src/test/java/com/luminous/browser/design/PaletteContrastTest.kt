package com.luminous.browser.design

import com.luminous.browser.ui.theme.LuminousContrast
import com.luminous.browser.ui.theme.LuminousPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The design system's colour contract, checked with real WCAG 2.1 maths instead of eyeballing a
 * screenshot.
 *
 * Text colours must reach at least 4.5:1 on every surface they are allowed on (AA for normal
 * text). Borders are deliberately excluded from text use and are asserted to stay below 3:1 so
 * nobody "helpfully" reuses [LuminousPalette.LINE] for a label.
 */
class PaletteContrastTest {

    private val surfaces = listOf(
        "ink" to LuminousPalette.INK,
        "panel" to LuminousPalette.PANEL,
        "raised" to LuminousPalette.RAISED
    )

    private val textColours = listOf(
        "paper" to LuminousPalette.PAPER,
        "muted" to LuminousPalette.MUTED,
        "amber" to LuminousPalette.AMBER,
        "shield" to LuminousPalette.SHIELD,
        "danger" to LuminousPalette.DANGER
    )

    @Test
    fun everyTextColourMeetsAaOnEverySurface() {
        textColours.forEach { (name, fg) ->
            surfaces.forEach { (surfaceName, bg) ->
                val ratio = LuminousContrast.ratio(fg, bg)
                assertTrue(
                    "$name on $surfaceName is ${"%.2f".format(ratio)}:1, below the 4.5:1 AA minimum",
                    ratio >= 4.5
                )
            }
        }
    }

    @Test
    fun primaryTextMeetsAaaOnTheAppBackground() {
        val ratio = LuminousContrast.ratio(LuminousPalette.PAPER, LuminousPalette.INK)
        assertTrue("paper on ink is ${"%.2f".format(ratio)}:1, below the 7:1 AAA minimum", ratio >= 7.0)
    }

    @Test
    fun buttonLabelIsReadableOnTheAccentFill() {
        // Primary buttons fill with amber and draw an ink label.
        val ratio = LuminousContrast.ratio(LuminousPalette.INK, LuminousPalette.AMBER)
        assertTrue("ink on amber is ${"%.2f".format(ratio)}:1, below the 4.5:1 AA minimum", ratio >= 4.5)
    }

    @Test
    fun paperIsUnreadableOnAmberSoTheButtonMustNotUseIt() {
        // Guards the inverse mistake: this is why PrimaryButton passes contentColor = Ink.
        val ratio = LuminousContrast.ratio(LuminousPalette.PAPER, LuminousPalette.AMBER)
        assertTrue("paper on amber unexpectedly reached ${"%.2f".format(ratio)}:1", ratio < 3.0)
    }

    @Test
    fun hairlineIsABorderNotATextColour() {
        surfaces.forEach { (surfaceName, bg) ->
            val ratio = LuminousContrast.ratio(LuminousPalette.LINE, bg)
            assertTrue(
                "line on $surfaceName is ${"%.2f".format(ratio)}:1 — too strong for a hairline or too weak to be a border",
                ratio >= 1.05 && ratio <= 3.0
            )
        }
    }

    @Test
    fun contrastMathsMatchesKnownReferenceValues() {
        // White on black is the canonical 21:1.
        assertEquals(21.0, LuminousContrast.ratio(0xFFFFFFFF, 0xFF000000), 0.01)
        // A colour against itself is always 1:1, regardless of channel order.
        assertEquals(1.0, LuminousContrast.ratio(LuminousPalette.AMBER, LuminousPalette.AMBER), 0.001)
    }

    @Test
    fun everyPaletteEntryIsOpaqueExceptTheScrim() {
        val opaque = listOf(
            LuminousPalette.INK, LuminousPalette.PANEL, LuminousPalette.RAISED,
            LuminousPalette.LINE, LuminousPalette.MUTED, LuminousPalette.PAPER,
            LuminousPalette.AMBER, LuminousPalette.SHIELD, LuminousPalette.DANGER
        )
        opaque.forEach { colour ->
            val alpha = (colour shr 24) and 0xFF
            assertEquals("palette colour ${colour.toString(16)} must be fully opaque", 0xFFL, alpha)
        }
        val scrimAlpha = (LuminousPalette.SCRIM shr 24) and 0xFF
        assertTrue("scrim must be partially transparent", scrimAlpha >= 1L && scrimAlpha < 0xFFL)
    }

    @Test
    fun paletteColoursAreDistinct() {
        val all = listOf(
            LuminousPalette.INK, LuminousPalette.PANEL, LuminousPalette.RAISED,
            LuminousPalette.LINE, LuminousPalette.MUTED, LuminousPalette.PAPER,
            LuminousPalette.AMBER, LuminousPalette.SHIELD, LuminousPalette.DANGER
        )
        assertEquals("a palette colour is duplicated", all.size, all.distinct().size)
    }
}
