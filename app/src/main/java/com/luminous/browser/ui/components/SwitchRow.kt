package com.luminous.browser.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Spacing

/**
 * Switch with a title and an explanatory line.
 *
 * Every protection switch states what it actually does in [subtitle] — no switch in Luminous is
 * allowed to imply a guarantee the engine cannot keep. The switch inherits the theme's amber
 * primary colour, so there is exactly one accent in the UI.
 */
@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(end = Spacing.lg)
        ) {
            Text(title, color = Paper, style = LuminousFonts.sectionTitle)
            Text(subtitle, color = Muted, style = LuminousFonts.rowDetail)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
