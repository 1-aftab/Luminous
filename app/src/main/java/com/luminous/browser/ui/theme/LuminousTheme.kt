package com.luminous.browser.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------------------------
// Colours. Defined once, here, and imported everywhere else. Nothing outside this file may
// declare a literal colour value.
// ---------------------------------------------------------------------------------------------

internal val Ink = Color(LuminousPalette.INK)
internal val Panel = Color(LuminousPalette.PANEL)
internal val Raised = Color(LuminousPalette.RAISED)
internal val Line = Color(LuminousPalette.LINE)
internal val Muted = Color(LuminousPalette.MUTED)
internal val Paper = Color(LuminousPalette.PAPER)
internal val Amber = Color(LuminousPalette.AMBER)
internal val Shield = Color(LuminousPalette.SHIELD)
internal val Danger = Color(LuminousPalette.DANGER)
internal val Scrim = Color(LuminousPalette.SCRIM)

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
    val sheet = RoundedCornerShape(
        topStart = Dimens.RADIUS_SHEET.dp,
        topEnd = Dimens.RADIUS_SHEET.dp
    )
}

// ---------------------------------------------------------------------------------------------
// Typography. One scale. Components use these; ad-hoc fontSize declarations are not allowed in
// new code. Existing screens migrate in Phase 2 along with their layout rebuild.
// ---------------------------------------------------------------------------------------------

internal object LuminousFonts {

    val display = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-0.8).sp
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

    /** The brand mark's serif "L". */
    val brandMark = TextStyle(
        fontSize = 19.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium
    )
}

private val MaterialTypography = Typography(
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

private val LuminousDarkScheme = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    primaryContainer = Raised,
    onPrimaryContainer = Paper,
    secondary = Shield,
    onSecondary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Panel,
    onSurface = Paper,
    surfaceVariant = Raised,
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = Danger,
    onError = Ink,
    scrim = Scrim
)

/** Wraps the app so Material 3 surfaces, switches and dialogs inherit the Luminous identity. */
@Composable
internal fun LuminousTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LuminousDarkScheme,
        typography = MaterialTypography,
        shapes = MaterialShapes,
        content = content
    )
}
