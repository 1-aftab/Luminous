package com.luminous.browser.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Muted

/**
 * Toolbar / row icon button.
 *
 * [description] is mandatory: every icon-only control carries a content description for
 * accessibility. Disabled buttons dim instead of disappearing so the toolbar never reflows.
 *
 * Note for Phase 2: the visual size is 40 dp while the touch minimum is 48 dp; the rebuilt
 * toolbar composes controls at 48 dp with 20 dp glyphs.
 */
@Composable
internal fun IconAction(
    icon: ImageVector,
    description: String,
    tint: Color = Muted,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(Dimens.ICON_BUTTON_SIZE.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(Dimens.ICON_MD.dp)
        )
    }
}
