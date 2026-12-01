package com.luminous.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.DangerSoft
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/** The single emphasised action on a screen. Monochrome emphasis fill and contrasting label. */
@Composable
internal fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIcon: ImageVector? = null,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.PRIMARY_BUTTON_HEIGHT.dp),
        shape = Radius.md,
        colors = ButtonDefaults.buttonColors(
            containerColor = Amber,
            contentColor = OnAmber,
            disabledContainerColor = Raised,
            disabledContentColor = Muted
        ),
        elevation = null
    ) {
        Text(text, style = LuminousFonts.action)
        if (trailingIcon != null) {
            Spacer(Modifier.width(Spacing.sm))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(Dimens.ICON_SM.dp))
        }
    }
}

/** Quiet, compact action used inside sheets: hairline outline and neutral label. */
@Composable
internal fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(Dimens.CONTROL_HEIGHT.dp),
        shape = Radius.sm,
        border = BorderStroke(Dimens.HAIRLINE.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = AmberText,
            disabledContentColor = Muted
        )
    ) {
        Text(text, style = LuminousFonts.action)
    }
}

/** Semantic flavour of a [TonalButton]. */
internal enum class Tone { Neutral, Danger }

/**
 * Filled-but-quiet action for secondary sheet actions such as "Clear browsing data": a raised
 * fill with an ink label, or a soft red fill for [Tone.Danger].
 */
@Composable
internal fun TonalButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Tone = Tone.Neutral,
    onClick: () -> Unit
) {
    val container = if (tone == Tone.Danger) DangerSoft else Raised
    Row(
        modifier
            .fillMaxWidth()
            .height(Dimens.CONTROL_HEIGHT.dp)
            .clip(Radius.md)
            .background(container)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = Paper,
                modifier = Modifier.size(Dimens.ICON_SM.dp)
            )
            Spacer(Modifier.width(Spacing.sm))
        }
        Text(text, color = Paper, style = LuminousFonts.action)
    }
}
