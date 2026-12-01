package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised

/** Glyph on a raised rounded tile: the leading visual for tiles, rows and empty states. */
@Composable
internal fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    tint: Color = Amber,
    container: Color = Raised
) {
    Box(
        modifier
            .size(size)
            .clip(Radius.sm)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(Dimens.ICON_MD.dp))
    }
}
