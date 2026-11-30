package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius

/**
 * The Luminous identity mark: a serif "L" inside a bordered graphite tile.
 * Original artwork — no third-party trademarks are reproduced anywhere in this project.
 */
@Composable
internal fun BrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(Radius.xs)
            .background(Panel)
            .border(Dimens.HAIRLINE.dp, Amber.copy(alpha = 0.6f), Radius.xs),
        contentAlignment = Alignment.Center
    ) {
        Text("L", color = Amber, style = LuminousFonts.brandMark)
    }
}
