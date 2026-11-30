package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Spacing

/**
 * A single number with a label. The value must always come from a real engine decision —
 * this component never formats, invents or extrapolates a statistic.
 */
@Composable
internal fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(Radius.md)
            .background(Raised)
            .padding(Spacing.md)
    ) {
        Text(value, color = Paper, style = LuminousFonts.stat)
        Text(label, color = Muted, style = LuminousFonts.rowDetail)
    }
}
