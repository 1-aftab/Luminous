package com.luminous.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/**
 * Single-choice selector drawn as one raised track with a sliding-looking highlighted segment.
 *
 * Used for the theme picker (Light / Dark / System) and any other small mutually exclusive
 * choice; the selected segment lifts to the card surface with a neutral border and contrasting label, the
 * others stay quiet. Exposed to accessibility as a radio group.
 */
@Composable
internal fun <T> SegmentedOptions(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: (T) -> String,
    icon: ((T) -> ImageVector)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(Radius.md)
            .background(Raised)
            .border(Dimens.HAIRLINE.dp, Line, Radius.md)
            .padding(Dimens.SPACE_XS.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SPACE_XS.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val fill by animateColorAsState(
                targetValue = if (isSelected) Panel else Color.Transparent,
                animationSpec = tween(Dimens.MOTION_FAST),
                label = "segmentFill"
            )
            val content by animateColorAsState(
                targetValue = if (isSelected) AmberText else Muted,
                animationSpec = tween(Dimens.MOTION_FAST),
                label = "segmentContent"
            )
            Row(
                Modifier
                    .weight(1f)
                    .height(Dimens.CONTROL_HEIGHT.dp)
                    .clip(Radius.sm)
                    .background(fill)
                    .then(
                        if (isSelected) {
                            Modifier.border(Dimens.HAIRLINE.dp, Amber.copy(alpha = 0.5f), Radius.sm)
                        } else {
                            Modifier
                        }
                    )
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) }
                    )
                    .padding(horizontal = Spacing.sm),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                icon?.invoke(option)?.let {
                    Icon(it, contentDescription = null, tint = content, modifier = Modifier.size(Dimens.ICON_SM.dp))
                    Spacer(Modifier.width(Dimens.SPACE_XS.dp))
                }
                Text(label(option), color = content, style = LuminousFonts.action, maxLines = 1)
            }
        }
    }
}
