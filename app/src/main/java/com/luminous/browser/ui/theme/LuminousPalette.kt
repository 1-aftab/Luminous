package com.luminous.browser.ui.theme

/**
 * Single source of truth for every colour in Luminous — the Pearl & Gold identity as two
 * matched schemes that read as light and dark versions of the same product.
 *
 * Values are plain ARGB `Long`s on purpose: they can be asserted by plain JVM unit tests
 * (contrast ratios, palette completeness) without Compose or an Android runtime.
 *
 * Role names describe what a colour does, not what it looks like:
 *  - [background]  app canvas          - [surface]  cards, sheets, fields
 *  - [raised]      secondary surface   - [line]     hairline borders and dividers
 *  - [text]        primary text        - [muted]    secondary text
 *  - [accent]      gold: fills, icons, indicators (never body text in the light scheme)
 *  - [onAccent]    label on a gold fill
 *  - [accentText]  text-safe gold. The bright accent is below AA on pearl, so light deepens it.
 *  - [selected]    soft gold-tinted selected background, [onSelected] its label
 *  - [shield]      protection / secure semantics   - [danger] destructive semantics
 *  - [scrim]       dims the app behind a sheet
 */
internal data class LuminousScheme(
    val name: String,
    val background: Long,
    val surface: Long,
    val raised: Long,
    val line: Long,
    val text: Long,
    val muted: Long,
    val accent: Long,
    val onAccent: Long,
    val accentText: Long,
    val selected: Long,
    val onSelected: Long,
    val shield: Long,
    val danger: Long,
    val scrim: Long
)

internal object LuminousPalette {

    /** Pearl & Gold — light. Warm pearl canvas, white cards, deep gold for text. */
    val Light = LuminousScheme(
        name = "light",
        background = 0xFFF5F3EE,
        surface = 0xFFFFFFFF,
        raised = 0xFFE6E1D7,
        line = 0xFFD8D2C6,
        text = 0xFF20232B,
        muted = 0xFF68645D,
        accent = 0xFFC58A32,
        onAccent = 0xFF20232B,
        accentText = 0xFF855613,
        selected = 0xFFF3E9D8,
        onSelected = 0xFF3F2E12,
        shield = 0xFF276A4D,
        danger = 0xFFB3261E,
        scrim = 0x52000000
    )

    /** Pearl & Gold — dark. Charcoal canvas, graphite cards, warm gold accent. */
    val Dark = LuminousScheme(
        name = "dark",
        background = 0xFF141414,
        surface = 0xFF202020,
        raised = 0xFF2B2925,
        line = 0xFF3A3833,
        text = 0xFFF5F3EE,
        muted = 0xFFB9B3A8,
        accent = 0xFFD6A34F,
        onAccent = 0xFF141414,
        accentText = 0xFFD6A34F,
        selected = 0xFF372F20,
        onSelected = 0xFFF5F3EE,
        shield = 0xFF8FD3B0,
        danger = 0xFFE59A8A,
        scrim = 0x7A000000
    )

    /** Both schemes, for tests that must hold in either theme. */
    val schemes: List<LuminousScheme> = listOf(Light, Dark)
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
