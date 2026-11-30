package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/** Wide secondary action: "New tab", "Private", and future quick actions. */
@Composable
internal fun ActionPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .height(Dimens.CONTROL_HEIGHT.dp)
            .clip(Radius.md)
            .background(Raised)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Amber,
            modifier = Modifier.size(Dimens.ICON_SM.dp)
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(label, color = Paper, style = LuminousFonts.action)
    }
}
