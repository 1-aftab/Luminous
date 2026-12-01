package com.luminous.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Selected
import com.luminous.browser.ui.theme.Spacing

/** The engines Luminous can search with. Resolved into URLs by `resolveUrl`; this is presentation only. */
internal val SEARCH_ENGINES: List<String> = listOf("DuckDuckGo", "Google", "Bing", "Brave Search")

/**
 * Search-engine picker. Each option shows an initial-letter tile (never a third-party logo),
 * the engine name and a high-contrast check when selected.
 */
@Composable
internal fun EnginePickerDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        shape = Radius.lg,
        // Material tints elevated surfaces with the primary; the dialog stays a plain card.
        tonalElevation = 0.dp,
        titleContentColor = Paper,
        textContentColor = Paper,
        title = { Text("Search engine", style = LuminousFonts.title) },
        text = {
            Column {
                SEARCH_ENGINES.forEach { engine ->
                    EngineOption(
                        engine = engine,
                        selected = engine == current,
                        onClick = {
                            onSelect(engine)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = AmberText, style = LuminousFonts.action)
            }
        }
    )
}

@Composable
private fun EngineOption(engine: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Radius.sm)
            .background(if (selected) Selected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (selected) Amber else Raised),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = engine.take(1).uppercase(),
                color = if (selected) OnAmber else AmberText,
                style = LuminousFonts.sectionTitle
            )
        }
        Spacer(Modifier.width(Spacing.lg))
        Text(engine, color = Paper, style = LuminousFonts.sectionTitle, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = "Selected", tint = Amber, modifier = Modifier.size(Dimens.ICON_MD.dp))
        }
    }
}
