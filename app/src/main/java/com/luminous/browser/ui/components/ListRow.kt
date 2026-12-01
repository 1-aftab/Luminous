package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/**
 * A tappable row: leading icon tile, title, secondary line, optional trailing control.
 *
 * Used for settings entries, bookmarks, history and menus so they share one rhythm.
 * Flat rows sit inside a [LuminousCard] that draws the dividers; [card] rows draw their own
 * border so a list of them reads as a stack of cards.
 */
@Composable
internal fun ListRow(
    title: String,
    detail: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = trailing == null,
    card: Boolean = false,
    iconTint: Color = Amber
) {
    val shape = Radius.md
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (card) {
                    Modifier
                        .clip(shape)
                        .border(Dimens.HAIRLINE.dp, Line, shape)
                } else {
                    Modifier.clip(Radius.sm)
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md, horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(Radius.sm)
                .background(Raised),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(Dimens.ICON_MD.dp))
        }
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                style = LuminousFonts.sectionTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                color = Muted,
                style = LuminousFonts.rowDetail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(Spacing.sm))
            trailing()
        } else if (chevron) {
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(Dimens.ICON_MD.dp)
            )
        }
    }
}
