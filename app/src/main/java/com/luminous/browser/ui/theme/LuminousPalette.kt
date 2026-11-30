package com.luminous.browser.ui.theme

/**
 * Single source of truth for every colour in Luminous.
 *
 * Values are plain ARGB `Long` constants on purpose: they can be asserted by plain JVM unit
 * tests (contrast ratios, palette completeness) without Compose or an Android runtime, and the
 * same numbers can be consumed by a future Compose Multiplatform desktop target.
 *
 * Phase 1 implements the dark scheme only. A light scheme is intentionally absent until the
 * appearance setting that uses it actually exists — no dead tokens.
 */
internal object LuminousPalette {

    /** App background. Deep graphite, not pure black. */
    const val INK: Long = 0xFF0C0E0D

    /** Charcoal surface: sheets, the address field, cards. */
    const val PANEL: Long = 0xFF131715

    /** Raised surface: rows, pills, stat tiles, pressed states. */
    const val RAISED: Long = 0xFF1A201D

    /** Hairline borders and dividers. Never used for text. */
    const val LINE: Long = 0xFF2B322E

    /** Secondary text. Meets WCAG AA on every surface above. */
    const val MUTED: Long = 0xFF929A95

    /** Primary text. */
    const val PAPER: Long = 0xFFE9EDE9

    /** The single accent: warm amber. Used for state and emphasis, never decoration. */
    const val AMBER: Long = 0xFFD3B47B

    /** Protection / secure-connection semantics. */
    const val SHIELD: Long = 0xFF83CDAA

    /** Destructive semantics. */
    const val DANGER: Long = 0xFFD08A7A

    /** Modal scrim (48% black). */
    const val SCRIM: Long = 0x7A000000
}

/**
 * WCAG 2.1 relative-luminance and contrast maths, kept out of Compose so the design system can
 * be verified by unit tests. This is what stops "looks fine on my screen" from becoming a
 * readability regression.
 */
internal object LuminousContrast {

    private fun channel(argb: Long, shift: Int): Double =
        (((argb shr shift) and 0xFF).toDouble()) / 255.0

    private fun linearize(value: Double): Double =
        if (value <= 0.03928) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)

    fun relativeLuminance(argb: Long): Double {
        val r = linearize(channel(argb, 16))
        val g = linearize(channel(argb, 8))
        val b = linearize(channel(argb, 0))
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** Contrast ratio between two opaque colours, always >= 1.0. */
    fun ratio(first: Long, second: Long): Double {
        val a = relativeLuminance(first)
        val b = relativeLuminance(second)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
