package com.luminous.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------------------------
// Colours. Every colour in the app resolves through the properties at the bottom of this file,
// which read the active scheme. Nothing outside this file declares a literal colour value, so a
// theme switch reaches every screen at once.
// ---------------------------------------------------------------------------------------------

private fun colour(argb: Long) = Color(argb)

private val PearlLightScheme: ColorScheme = lightColorScheme(
    primary = colour(LuminousPalette.Light.accent),
    onPrimary = colour(LuminousPalette.Light.onAccent),
    primaryContainer = colour(LuminousPalette.Light.selected),
    onPrimaryContainer = colour(LuminousPalette.Light.onSelected),
    inversePrimary = colour(LuminousPalette.Dark.accentText),
    secondary = colour(LuminousPalette.Light.shield),
    onSecondary = colour(LuminousPalette.Light.surface),
    secondaryContainer = colour(0xFFDCEFE6),
    onSecondaryContainer = colour(0xFF1C4A35),
    tertiary = colour(LuminousPalette.Light.accentText),
    onTertiary = colour(LuminousPalette.Light.surface),
    tertiaryContainer = colour(LuminousPalette.Light.selected),
    onTertiaryContainer = colour(LuminousPalette.Light.onSelected),
    background = colour(LuminousPalette.Light.background),
    onBackground = colour(LuminousPalette.Light.text),
    surface = colour(LuminousPalette.Light.surface),
    onSurface = colour(LuminousPalette.Light.text),
    surfaceVariant = colour(LuminousPalette.Light.raised),
    onSurfaceVariant = colour(LuminousPalette.Light.muted),
    surfaceTint = colour(LuminousPalette.Light.accent),
    inverseSurface = colour(LuminousPalette.Light.text),
    inverseOnSurface = colour(LuminousPalette.Light.background),
    error = colour(LuminousPalette.Light.danger),
    onError = colour(LuminousPalette.Light.surface),
    errorContainer = colour(0xFFF9DEDC),
    onErrorContainer = colour(0xFF410E0B),
    outline = colour(LuminousPalette.Light.line),
    outlineVariant = colour(LuminousPalette.Light.line),
    scrim = colour(LuminousPalette.Light.scrim),
    surfaceBright = colour(LuminousPalette.Light.surface),
    surfaceContainerLowest = colour(LuminousPalette.Light.surface),
    surfaceContainerLow = colour(LuminousPalette.Light.background),
    surfaceContainer = colour(0xFFEDE9E1),
    surfaceContainerHigh = colour(LuminousPalette.Light.raised),
    surfaceContainerHighest = colour(LuminousPalette.Light.raised),
    surfaceDim = colour(0xFFDED9CF)
)

private val PearlDarkScheme: ColorScheme = darkColorScheme(
    primary = colour(LuminousPalette.Dark.accent),
    onPrimary = colour(LuminousPalette.Dark.onAccent),
    primaryContainer = colour(LuminousPalette.Dark.selected),
    onPrimaryContainer = colour(LuminousPalette.Dark.onSelected),
    inversePrimary = colour(LuminousPalette.Light.accentText),
    secondary = colour(LuminousPalette.Dark.shield),
    onSecondary = colour(LuminousPalette.Dark.background),
    secondaryContainer = colour(0xFF1E3A2D),
    onSecondaryContainer = colour(0xFFBFEBD4),
    tertiary = colour(LuminousPalette.Dark.accentText),
    onTertiary = colour(LuminousPalette.Dark.background),
    tertiaryContainer = colour(LuminousPalette.Dark.selected),
    onTertiaryContainer = colour(LuminousPalette.Dark.onSelected),
    background = colour(LuminousPalette.Dark.background),
    onBackground = colour(LuminousPalette.Dark.text),
    surface = colour(LuminousPalette.Dark.surface),
    onSurface = colour(LuminousPalette.Dark.text),
    surfaceVariant = colour(LuminousPalette.Dark.raised),
    onSurfaceVariant = colour(LuminousPalette.Dark.muted),
    surfaceTint = colour(LuminousPalette.Dark.accent),
    inverseSurface = colour(LuminousPalette.Light.text),
    inverseOnSurface = colour(LuminousPalette.Light.background),
    error = colour(LuminousPalette.Dark.danger),
    onError = colour(LuminousPalette.Dark.background),
    errorContainer = colour(0xFF4A2320),
    onErrorContainer = colour(0xFFF6C4B8),
    outline = colour(LuminousPalette.Dark.line),
    outlineVariant = colour(LuminousPalette.Dark.line),
    scrim = colour(LuminousPalette.Dark.scrim),
    surfaceBright = colour(LuminousPalette.Dark.raised),
    surfaceContainerLowest = colour(0xFF0F0F0F),
    surfaceContainerLow = colour(0xFF1A1A1A),
    surfaceContainer = colour(LuminousPalette.Dark.surface),
    surfaceContainerHigh = colour(LuminousPalette.Dark.raised),
    surfaceContainerHighest = colour(LuminousPalette.Dark.raised),
    surfaceDim = colour(LuminousPalette.Dark.background)
)

// ---------------------------------------------------------------------------------------------
// Spacing and radius, as Compose units.
// ---------------------------------------------------------------------------------------------

internal object Spacing {
    val xs = Dimens.SPACE_XS.dp
    val sm = Dimens.SPACE_SM.dp
    val md = Dimens.SPACE_MD.dp
    val lg = Dimens.SPACE_LG.dp
    val xl = Dimens.SPACE_XL.dp
    val xxl = Dimens.SPACE_XXL.dp
    val xxxl = Dimens.SPACE_3XL.dp
}

internal object Radius {
    val xs = RoundedCornerShape(Dimens.RADIUS_XS.dp)
    val sm = RoundedCornerShape(Dimens.RADIUS_SM.dp)
    val md = RoundedCornerShape(Dimens.RADIUS_MD.dp)
    val lg = RoundedCornerShape(Dimens.RADIUS_LG.dp)
    val xl = RoundedCornerShape(Dimens.RADIUS_XL.dp)
    val sheet = RoundedCornerShape(
        topStart = Dimens.RADIUS_SHEET.dp,
        topEnd = Dimens.RADIUS_SHEET.dp
    )
}

// ---------------------------------------------------------------------------------------------
// Typography. One scale. Components use these; ad-hoc fontSize declarations are not allowed in
// new code.
// ---------------------------------------------------------------------------------------------

internal object LuminousFonts {

    /** Home hero and onboarding headlines. */
    val display = TextStyle(
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.0).sp
    )

    val title = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    )

    val sectionTitle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Medium
    )

    val rowTitle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    )

    val rowDetail = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal
    )

    val body = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    )

    val caption = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    )

    val stat = TextStyle(
        fontSize = 22.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold
    )

    /** Dashboard headline numbers. */
    val statLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.6).sp
    )

    val action = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )

    /** Small uppercase label: section headers, status lines. */
    val overline = TextStyle(
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp
    )

    /** The letter-spaced "LUMINOUS" wordmark. */
    val wordmark = TextStyle(
        fontSize = 12.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.2.sp
    )

    /** The brand mark's serif "L". */
    val brandMark = TextStyle(
        fontSize = 18.sp,
        lineHeight = 18.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium
    )
}

private val MaterialTypography = Typography(
    displaySmall = LuminousFonts.display,
    titleLarge = LuminousFonts.title,
    titleMedium = LuminousFonts.sectionTitle,
    bodyLarge = LuminousFonts.body,
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = LuminousFonts.caption,
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

private val MaterialShapes = Shapes(
    extraSmall = Radius.xs,
    small = Radius.sm,
    medium = Radius.md,
    large = Radius.lg,
    extraLarge = Radius.sheet
)

// ---------------------------------------------------------------------------------------------
// Theme-aware roles. Screens import these names; each resolves to the active scheme.
// ---------------------------------------------------------------------------------------------

/** App canvas. */
internal val Ink: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.background

/** Card, sheet and field surface. */
internal val Panel: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surface

/** Secondary surface: pills, tiles, placeholder areas. */
internal val Raised: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surfaceVariant

/** Hairline borders and dividers. Never used for text. */
internal val Line: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.outline

/** Secondary text. */
internal val Muted: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurfaceVariant

/** Primary text. */
internal val Paper: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onBackground

/** The gold accent: fills, icons, indicators. Not for text in the light scheme — see [AmberText]. */
internal val Amber: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.primary

/** Label drawn on top of an [Amber] fill. */
internal val OnAmber: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onPrimary

/** Text-safe gold for labels, links and highlighted copy. */
internal val AmberText: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.tertiary

/** Soft gold-tinted background for selected states. */
internal val Selected: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.primaryContainer

/** Label on [Selected]. */
internal val OnSelected: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onPrimaryContainer

/** Protection / secure-connection semantics. */
internal val Shield: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.secondary

/** Destructive semantics. */
internal val Danger: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.error

/** Destructive action background (tonal), with [Paper] as its label. */
internal val DangerSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.errorContainer

/** Modal scrim. */
internal val Scrim: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.scrim

/**
 * Wraps the app so Material 3 surfaces, switches and dialogs inherit the Luminous identity.
 *
 * [themeMode] picks the Pearl & Gold scheme: explicitly, or by following the system's dark mode.
 */
@Composable
internal fun LuminousTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) PearlDarkScheme else PearlLightScheme,
        typography = MaterialTypography,
        shapes = MaterialShapes,
        content = content
    )
}

/** Whether the active scheme is the dark one. Drives system-bar icon contrast. */
@Composable
@ReadOnlyComposable
internal fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
