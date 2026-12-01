package com.luminous.browser.ui.theme

/**
 * Spacing, radius, sizing and motion tokens.
 *
 * Pure integers (device-independent pixels) so they can be asserted by unit tests without
 * Compose, and converted to `Dp` at the Compose boundary in [Spacing] / [Radius].
 *
 * The scale is a strict 4 dp ladder shared by every screen, so a phone and a tablet differ only
 * in how much content fits, never in rhythm.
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
    const val RADIUS_XS = 8      // small chips, badges
    const val RADIUS_SM = 12     // rows, buttons, small controls, brand tile
    const val RADIUS_MD = 16     // address field, cards, pills
    const val RADIUS_LG = 20     // floating toolbars, dialogs
    const val RADIUS_XL = 24     // large dialogs on tablets
    const val RADIUS_SHEET = 26  // bottom sheet top corners

    // Sizing
    const val TOUCH_TARGET_MIN = 48
    const val ICON_BUTTON_SIZE = 44
    const val ICON_SM = 17
    const val ICON_MD = 19
    const val ICON_LG = 24
    const val CONTROL_HEIGHT = 44
    const val ADDRESS_FIELD_HEIGHT = 46
    const val PRIMARY_BUTTON_HEIGHT = 52
    const val SHEET_GRABBER_WIDTH = 34
    const val SHEET_GRABBER_HEIGHT = 4
    const val HAIRLINE = 1

    // Elevation: shadows are a light-theme device; dark theme relies on borders instead.
    const val ELEVATION_CARD = 1
    const val ELEVATION_FLOATING = 6

    // Width ceilings so sheets and scrollable screens stay readable on tablets.
    const val SHEET_MAX_WIDTH = 640
    const val CONTENT_MAX_WIDTH = 640

    // Motion (milliseconds) — short, light, never decorative
    const val MOTION_FAST = 150
    const val MOTION_STANDARD = 200
    const val MOTION_SHEET = 260
}
