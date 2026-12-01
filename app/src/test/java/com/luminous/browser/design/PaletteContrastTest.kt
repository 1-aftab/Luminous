package com.luminous.browser.design

import com.luminous.browser.ui.theme.LuminousContrast
import com.luminous.browser.ui.theme.LuminousPalette
import com.luminous.browser.ui.theme.LuminousScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The design system's colour contract, checked with real WCAG 2.1 maths instead of eyeballing a
 * screenshot — for both the Pearl (light) and the charcoal (dark) scheme, so neither theme can
 * regress on its own.
 *
 * Text colours must reach at least 4.5:1 on every surface they are allowed on (AA for normal
 * text). Borders are deliberately excluded from text use and are asserted to stay below 3:1 so
 * nobody "helpfully" reuses `line` for a label. Selected tints must stay tints.
 */
class PaletteContrastTest {

    private fun surfaces(scheme: LuminousScheme) = listOf(
        "background" to scheme.background,
        "surface" to scheme.surface,
        "raised" to scheme.raised
    )

    private fun textColours(scheme: LuminousScheme) = listOf(
        "text" to scheme.text,
        "muted" to scheme.muted,
        "accentText" to scheme.accentText,
        "shield" to scheme.shield,
        "danger" to scheme.danger
    )

    private fun allPaletteEntries(scheme: LuminousScheme) = listOf(
        scheme.background, scheme.surface, scheme.raised, scheme.line, scheme.text, scheme.muted,
        scheme.accent, scheme.onAccent, scheme.accentText, scheme.selected, scheme.onSelected,
        scheme.shield, scheme.danger
    )

    @Test
    fun thereAreExactlyTwoMatchedSchemes() {
        assertEquals(listOf("light", "dark"), LuminousPalette.schemes.map { it.name })
        assertEquals(2, LuminousPalette.schemes.size)
    }

    @Test
    fun everyTextColourMeetsAaOnEverySurface_inBothThemes() {
        LuminousPalette.schemes.forEach { scheme ->
            textColours(scheme).forEach { (name, fg) ->
                surfaces(scheme).forEach { (surfaceName, bg) ->
                    val ratio = LuminousContrast.ratio(fg, bg)
                    assertTrue(
                        "[${scheme.name}] $name on $surfaceName is ${"%.2f".format(ratio)}:1, below the 4.5:1 AA minimum",
                        ratio >= 4.5
                    )
                }
            }
        }
    }

    @Test
    fun primaryTextMeetsAaaOnTheAppBackground_inBothThemes() {
        LuminousPalette.schemes.forEach { scheme ->
            val ratio = LuminousContrast.ratio(scheme.text, scheme.background)
            assertTrue(
                "[${scheme.name}] text on background is ${"%.2f".format(ratio)}:1, below the 7:1 AAA minimum",
                ratio >= 7.0
            )
        }
    }

    @Test
    fun buttonLabelIsReadableOnTheAccentFill_inBothThemes() {
        // Primary buttons fill with gold and draw an ink label.
        LuminousPalette.schemes.forEach { scheme ->
            val ratio = LuminousContrast.ratio(scheme.onAccent, scheme.accent)
            assertTrue(
                "[${scheme.name}] onAccent on accent is ${"%.2f".format(ratio)}:1, below the 4.5:1 AA minimum",
                ratio >= 4.5
            )
        }
    }

    @Test
    fun brightAccentIsNotBodyTextInTheLightScheme_soAccentTextExists() {
        // The specified light accent (#C58A32) is below AA on pearl. That is exactly why the light
        // scheme carries a deeper, text-safe gold — and why screens must use it for labels.
        val light = LuminousPalette.Light
        assertTrue(LuminousContrast.ratio(light.accent, light.surface) < 4.5)
        assertTrue(LuminousContrast.ratio(light.accentText, light.surface) >= 4.5)
        assertTrue("light accent text must differ from the fill accent", light.accentText != light.accent)
        // In the dark scheme the bright gold already passes, so both roles are the same colour.
        val dark = LuminousPalette.Dark
        assertEquals(dark.accent, dark.accentText)
    }

    @Test
    fun selectedTintIsSubtleAndItsLabelStaysReadable_inBothThemes() {
        LuminousPalette.schemes.forEach { scheme ->
            surfaces(scheme).forEach { (surfaceName, bg) ->
                val ratio = LuminousContrast.ratio(scheme.selected, bg)
                assertTrue(
                    "[${scheme.name}] selected vs $surfaceName is ${"%.2f".format(ratio)}:1 — must stay a tint (1.05–2.0)",
                    ratio >= 1.05 && ratio <= 2.0
                )
            }
            val label = LuminousContrast.ratio(scheme.onSelected, scheme.selected)
            assertTrue("[${scheme.name}] onSelected on selected is ${"%.2f".format(label)}:1", label >= 4.5)
            val accentOnSelected = LuminousContrast.ratio(scheme.accentText, scheme.selected)
            assertTrue("[${scheme.name}] accentText on selected is ${"%.2f".format(accentOnSelected)}:1", accentOnSelected >= 4.5)
        }
    }

    @Test
    fun hairlineIsABorderNotATextColour_inBothThemes() {
        LuminousPalette.schemes.forEach { scheme ->
            surfaces(scheme).forEach { (surfaceName, bg) ->
                val ratio = LuminousContrast.ratio(scheme.line, bg)
                assertTrue(
                    "[${scheme.name}] line on $surfaceName is ${"%.2f".format(ratio)}:1 — too strong for a hairline or too weak to be a border",
                    ratio >= 1.05 && ratio <= 3.0
                )
            }
        }
    }

    @Test
    fun contrastMathsMatchesKnownReferenceValues() {
        // White on black is the canonical 21:1.
        assertEquals(21.0, LuminousContrast.ratio(0xFFFFFFFF, 0xFF000000), 0.01)
        // A colour against itself is always 1:1, regardless of channel order.
        assertEquals(1.0, LuminousContrast.ratio(LuminousPalette.Light.accent, LuminousPalette.Light.accent), 0.001)
    }

    @Test
    fun everyPaletteEntryIsOpaqueExceptTheScrim_inBothThemes() {
        LuminousPalette.schemes.forEach { scheme ->
            allPaletteEntries(scheme).forEach { colour ->
                val alpha = (colour shr 24) and 0xFF
                assertEquals("[${scheme.name}] palette colour ${colour.toString(16)} must be fully opaque", 0xFFL, alpha)
            }
            val scrimAlpha = (scheme.scrim shr 24) and 0xFF
            assertTrue("[${scheme.name}] scrim must be partially transparent", scrimAlpha >= 1L && scrimAlpha < 0xFFL)
        }
    }

    @Test
    fun visualRolesArePairwiseDistinctWithinAScheme() {
        // Roles that must never collapse into one another. onAccent / onSelected are allowed to
        // coincide with the ink or canvas colour, and the dark scheme's accentText equals its accent.
        LuminousPalette.schemes.forEach { scheme ->
            val roles = listOf(
                "background" to scheme.background, "surface" to scheme.surface, "raised" to scheme.raised,
                "line" to scheme.line, "text" to scheme.text, "muted" to scheme.muted,
                "accent" to scheme.accent, "selected" to scheme.selected,
                "shield" to scheme.shield, "danger" to scheme.danger
            )
            assertEquals(
                "[${scheme.name}] two visual roles share one colour: " +
                    roles.groupBy { it.second }.filterValues { it.size > 1 }.keys,
                roles.size,
                roles.map { it.second }.distinct().size
            )
        }
    }

    @Test
    fun lightAndDarkSchemesAreIndeedLightAndDark() {
        assertTrue(LuminousContrast.relativeLuminance(LuminousPalette.Light.background) > 0.5)
        assertTrue(LuminousContrast.relativeLuminance(LuminousPalette.Dark.background) < 0.05)
        assertTrue(LuminousContrast.relativeLuminance(LuminousPalette.Light.text) < 0.05)
        assertTrue(LuminousContrast.relativeLuminance(LuminousPalette.Dark.text) > 0.5)
    }
}
