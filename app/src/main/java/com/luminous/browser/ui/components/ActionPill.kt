package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised

/**
 * Wide secondary action: "New tab", "Private tab" and other quick actions.
 *
 * The default is a quiet raised pill with a neutral glyph; [emphasised] fills with a monochrome emphasis and a contrasting
 * label so the primary action in a row of pills is unmistakable.
 */
@Composable
internal fun ActionPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    emphasised: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier
            .height(Dimens.CONTROL_HEIGHT.dp)
            .clip(Radius.md)
            .background(if (emphasised) Amber else Raised)
            .border(
                width = Dimens.HAIRLINE.dp,
                color = if (emphasised) Amber else Line,
                shape = Radius.md
            )
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (emphasised) OnAmber else Amber,
            modifier = Modifier.size(Dimens.ICON_SM.dp)
        )
        Spacer(Modifier.width(Dimens.SPACE_SM.dp))
        Text(
            text = label,
            color = if (emphasised) OnAmber else Paper,
            style = LuminousFonts.action
        )
    }
}

/** Small rounded label: mode badges, status chips. */
@Composable
internal fun Badge(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = AmberText,
    container: androidx.compose.ui.graphics.Color = Raised
) {
    Row(
        modifier
            .clip(Radius.xs)
            .background(container)
            .padding(horizontal = Dimens.SPACE_SM.dp, vertical = Dimens.SPACE_XS.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(Dimens.SPACE_XS.dp))
        }
        Text(text, color = tint, style = LuminousFonts.overline)
    }
}
