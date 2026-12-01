package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Selected
import com.luminous.browser.ui.theme.Spacing

/**
 * The one card surface: rounded corners, hairline border, optional gold-tinted selected state.
 *
 * [selected] switches the fill to the soft gold tint and the border to gold, so "which item is
 * active" reads at a glance in both themes. [elevated] adds a faint shadow, which only shows in
 * the light scheme — the dark scheme relies on the border alone.
 */
@Composable
internal fun LuminousCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(Spacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = Radius.md
    val decorated = modifier
        .then(if (elevated) Modifier.shadow(Dimens.ELEVATION_CARD.dp, shape) else Modifier)
        .clip(shape)
        .background(if (selected) Selected else Panel)
        .border(
            width = Dimens.HAIRLINE.dp,
            color = if (selected) Amber.copy(alpha = 0.55f) else Line,
            shape = shape
        )
    Column(
        modifier = (if (onClick != null) decorated.clickable(onClick = onClick) else decorated)
            .padding(contentPadding),
        content = content
    )
}
