package com.luminous.browser.ui.components

import androidx.compose.foundation.Image
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.luminous.browser.R
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Paper

/** The app's monochrome L-and-star mark, shared by the launcher and in-app identity. */
@Composable
internal fun BrandMark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_luminous),
        contentDescription = "Luminous",
        modifier = modifier
    )
}

/** Neutral wordmark paired with [BrandMark] where a compact brand lockup is needed. */
@Composable
internal fun Wordmark(modifier: Modifier = Modifier, color: Color = Paper) {
    Text("LUMINOUS", color = color, style = LuminousFonts.wordmark, modifier = modifier)
}
