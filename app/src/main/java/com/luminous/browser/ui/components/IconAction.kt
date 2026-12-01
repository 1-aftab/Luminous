package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Raised

/**
 * Toolbar / row icon button.
 *
 * [description] is mandatory: every icon-only control carries a content description for
 * accessibility. Disabled buttons dim instead of disappearing so the toolbar never reflows.
 *
 * [container] draws a raised disc behind the glyph — used for the tab counter so it reads as a
 * control rather than a stray icon. [size] is the visual box; Material still guarantees a
 * minimum touch target around it.
 */
@Composable
internal fun IconAction(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = Muted,
    enabled: Boolean = true,
    container: Color? = null,
    size: Dp = Dimens.ICON_BUTTON_SIZE.dp,
    onClick: () -> Unit
) {
    val glyph = if (enabled) tint else tint.copy(alpha = 0.35f)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size)
    ) {
        if (container != null) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (enabled) container else container.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = if (enabled) tint else tint.copy(alpha = 0.35f),
                    modifier = Modifier.size(Dimens.ICON_SM.dp)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = glyph,
                modifier = Modifier.size(Dimens.ICON_MD.dp)
            )
        }
    }
}
