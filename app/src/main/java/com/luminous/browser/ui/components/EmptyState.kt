package com.luminous.browser.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Spacing

/** Explanation shown where a list has no rows yet. Always says what will appear and where it stays. */
@Composable
internal fun EmptyState(message: String) {
    Text(
        text = message,
        color = Muted,
        style = LuminousFonts.body,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.lg)
    )
}
