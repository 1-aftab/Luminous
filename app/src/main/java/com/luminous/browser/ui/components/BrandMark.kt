package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius

/**
 * The Luminous identity mark: a serif "L" on a gold tile.
 * Original artwork — no third-party trademarks are reproduced anywhere in this project.
 */
@Composable
internal fun BrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(Radius.sm).background(Amber),
        contentAlignment = Alignment.Center
    ) {
        Text("L", color = OnAmber, style = LuminousFonts.brandMark)
    }
}

/** The letter-spaced wordmark that always accompanies [BrandMark]. */
@Composable
internal fun Wordmark(modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = Paper) {
    Text("LUMINOUS", color = color, style = LuminousFonts.wordmark, modifier = modifier)
}
