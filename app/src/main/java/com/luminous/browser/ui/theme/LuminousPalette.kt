package com.luminous.browser.ui.theme

/**
 * Single source of truth for neutral colour roles in the white and black themes.
 *
 * Values are plain ARGB `Long`s on purpose: they can be asserted by plain JVM unit tests
 * (contrast ratios, palette completeness) without Compose or an Android runtime.
 *
 * Role names describe what a colour does, not what it looks like:
 *  - [background]  app canvas          - [surface]  cards, sheets, fields
 *  - [raised]      secondary surface   - [line]     hairline borders and dividers
 *  - [text]        primary text        - [muted]    secondary text
 *  - [accent]      monochrome emphasis for fills, icons and indicators
 *  - [onAccent]    label on an emphasis fill
 *  - [accentText]  accessible neutral emphasis for labels
 *  - [selected]    subtle selected background, [onSelected] its label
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

    /** White theme: neutral canvas, white surfaces, charcoal controls. */
    val Light = LuminousScheme(
        name = "white",
        background = 0xFFFFFFFF,
        surface = 0xFFF7F7F7,
        raised = 0xFFEDEDED,
        line = 0xFFD6D6D6,
        text = 0xFF111111,
        muted = 0xFF686868,
        accent = 0xFF171717,
        onAccent = 0xFFFFFFFF,
        accentText = 0xFF222222,
        selected = 0xFFE6E6E6,
        onSelected = 0xFF151515,
        shield = 0xFF4A4A4A,
        danger = 0xFF555555,
        scrim = 0x52000000
    )

    /** Black theme: deep black canvas, quiet graphite surfaces, white controls. */
    val Dark = LuminousScheme(
        name = "black",
        background = 0xFF000000,
        surface = 0xFF111111,
        raised = 0xFF1B1B1B,
        line = 0xFF343434,
        text = 0xFFF5F5F5,
        muted = 0xFFADADAD,
        accent = 0xFFF1F1F1,
        onAccent = 0xFF050505,
        accentText = 0xFFE8E8E8,
        selected = 0xFF292929,
        onSelected = 0xFFF5F5F5,
        shield = 0xFFC8C8C8,
        danger = 0xFFD0D0D0,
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
