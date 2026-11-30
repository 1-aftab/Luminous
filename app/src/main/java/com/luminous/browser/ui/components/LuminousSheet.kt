package com.luminous.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Scrim
import com.luminous.browser.ui.theme.Spacing

/**
 * Bottom sheet shell used by every modal surface (tabs, library, privacy, settings, about).
 *
 * Tapping the scrim dismisses; tapping the sheet content does not. The grabber and header are
 * consistent so sheets feel like one surface rather than five different ones.
 */
@Composable
internal fun LuminousSheet(
    onDismiss: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(Radius.sheet)
                .background(Panel)
                .clickable(enabled = false) {}
                .padding(
                    start = Spacing.xl,
                    end = Spacing.xl,
                    top = Spacing.md,
                    bottom = Spacing.xxl
                )
        ) {
            Box(
                Modifier
                    .width(Dimens.SHEET_GRABBER_WIDTH.dp)
                    .height(Dimens.SHEET_GRABBER_HEIGHT.dp)
                    .clip(CircleShape)
                    .background(Line)
                    .align(Alignment.CenterHorizontally)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.lg, bottom = Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    color = Paper,
                    style = LuminousFonts.title,
                    modifier = Modifier.weight(1f)
                )
                IconAction(Icons.Default.Close, "Close", onClick = onDismiss)
            }
            content()
        }
    }
}
