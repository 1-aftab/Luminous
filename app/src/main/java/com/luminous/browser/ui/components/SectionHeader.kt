package com.luminous.browser.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Spacing

/**
 * Small uppercase label that opens a group: settings categories, privacy sections, history days.
 * [trailing] hosts a quiet counter or hint aligned to the end of the row.
 */
@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = Spacing.xs, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = AmberText, style = LuminousFonts.overline)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}
