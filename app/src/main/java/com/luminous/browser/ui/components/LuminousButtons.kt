package com.luminous.browser.ui.components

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Ink
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/** The single emphasised action on a screen. Amber on graphite, ink-coloured label. */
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
        shape = Radius.sm,
        colors = ButtonDefaults.buttonColors(
            containerColor = Amber,
            contentColor = Ink,
            disabledContainerColor = Raised,
            disabledContentColor = Muted
        )
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
        if (trailingIcon != null) {
            Spacer(Modifier.width(Spacing.sm))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(Dimens.ICON_SM.dp))
        }
    }
}

/** Quiet, compact action used inside sheets and tours. */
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
        modifier = modifier,
        shape = Radius.sm,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Amber,
            disabledContentColor = Muted
        )
    ) {
        Text(text, style = LuminousFonts.caption)
    }
}
