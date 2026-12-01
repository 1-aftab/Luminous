package com.luminous.browser.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/**
 * Switch with a title and an explanatory line. The whole row toggles, so the touch target is the
 * full width rather than the 48 dp thumb.
 *
 * Every protection switch states what it actually does in [subtitle] — no switch in Luminous is
 * allowed to imply a guarantee the engine cannot keep. The switch uses neutral contrast when on, so there is
 * exactly one accent in the UI.
 */
@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onChange
            )
            .padding(vertical = Spacing.md, horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Amber, modifier = Modifier.size(Dimens.ICON_MD.dp))
            Spacer(Modifier.width(Spacing.md))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(end = Spacing.lg)
        ) {
            Text(title, color = Paper, style = LuminousFonts.sectionTitle)
            Text(subtitle, color = Muted, style = LuminousFonts.rowDetail)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Amber,
                checkedThumbColor = OnAmber,
                checkedBorderColor = Amber,
                uncheckedTrackColor = Raised,
                uncheckedThumbColor = Muted,
                uncheckedBorderColor = Line
            )
        )
    }
}
