package com.luminous.browser.ui.theme

/**
 * Spacing, radius, sizing and motion tokens.
 *
 * Pure integers (device-independent pixels) so they can be asserted by unit tests without
 * Compose, and converted to `Dp` at the Compose boundary in [Spacing] / [Radius].
 *
 * The scale is a strict 4 dp ladder. Screen-level padding that predates the system is
 * normalised in Phase 2 when those layouts are rebuilt; the component library introduced in
 * Phase 1 already uses these tokens exclusively.
 */
internal object Dimens {

    // Spacing ladder
    const val SPACE_XS = 4
    const val SPACE_SM = 8
    const val SPACE_MD = 12
    const val SPACE_LG = 16
    const val SPACE_XL = 20
    const val SPACE_XXL = 24
    const val SPACE_3XL = 32
    const val SPACE_4XL = 40

    // Corner radii
    const val RADIUS_XS = 8      // brand mark
    const val RADIUS_SM = 12     // rows, buttons, small controls
    const val RADIUS_MD = 16     // address field, pills, cards
    const val RADIUS_LG = 20
    const val RADIUS_SHEET = 26  // bottom sheet top corners

    // Sizing
    const val TOUCH_TARGET_MIN = 48
    const val ICON_BUTTON_SIZE = 40
    const val ICON_SM = 17
    const val ICON_MD = 19
    const val CONTROL_HEIGHT = 44
    const val PRIMARY_BUTTON_HEIGHT = 52
    const val SHEET_GRABBER_WIDTH = 34
    const val SHEET_GRABBER_HEIGHT = 4
    const val HAIRLINE = 1

    // Motion (milliseconds) — short, light, never decorative
    const val MOTION_FAST = 150
    const val MOTION_STANDARD = 200
}
