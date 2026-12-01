package com.luminous.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.luminous.browser.data.BrowserSettings
import com.luminous.browser.ui.components.ListRow
import com.luminous.browser.ui.components.LuminousCard
import com.luminous.browser.ui.components.SectionHeader
import com.luminous.browser.ui.components.SegmentedOptions
import com.luminous.browser.ui.components.SwitchRow
import com.luminous.browser.ui.components.TonalButton
import com.luminous.browser.ui.components.Tone
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Spacing
import com.luminous.browser.ui.theme.ThemeMode

/** Dividers start where row text starts: row inset + 36 dp icon tile + gap. */
private val RowTextInset = Spacing.lg + 36.dp + Spacing.lg

/**
 * Settings, grouped: Appearance, Privacy, Browser, VPN.
 *
 * The entries are the existing ones plus the theme selector, which persists through the same
 * DataStore preferences as every other setting.
 */
@Composable
internal fun SettingsContent(
    settings: BrowserSettings,
    themeMode: ThemeMode,
    bookmarkCount: Int,
    historyCount: Int,
    onThemeMode: (ThemeMode) -> Unit,
    onAdBlocking: (Boolean) -> Unit,
    onTrackerBlocking: (Boolean) -> Unit,
    onDesktopMode: (Boolean) -> Unit,
    onSearchEngine: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onClearData: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        SectionHeader("APPEARANCE")
        LuminousCard {
            Text("Theme", color = Paper, style = LuminousFonts.sectionTitle)
            Text("Applies to every screen. System follows your phone's dark mode.", color = Muted, style = LuminousFonts.rowDetail)
            Spacer(Modifier.height(Spacing.md))
            SegmentedOptions(
                options = ThemeMode.entries,
                selected = themeMode,
                onSelect = onThemeMode,
                label = { mode -> modeLabel(mode) },
                icon = { mode -> modeIcon(mode) }
            )
        }

        Spacer(Modifier.height(Spacing.xl))
        SectionHeader("PRIVACY")
        LuminousCard(contentPadding = PaddingValues(0.dp)) {
            SwitchRow(
                title = "Ad blocking",
                subtitle = "Filter known ad requests on device",
                checked = settings.adBlocking,
                onChange = onAdBlocking
            )
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = RowTextInset))
            SwitchRow(
                title = "Tracker protection",
                subtitle = "Filter known analytics requests",
                checked = settings.trackerBlocking,
                onChange = onTrackerBlocking
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        TonalButton(
            text = "Clear browsing data",
            icon = Icons.Default.DeleteOutline,
            tone = Tone.Danger,
            onClick = onClearData
        )

        Spacer(Modifier.height(Spacing.xl))
        SectionHeader("BROWSER")
        LuminousCard(contentPadding = PaddingValues(0.dp)) {
            ListRow("Search engine", settings.searchEngine, Icons.Default.Search, onClick = onSearchEngine)
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = RowTextInset))
            SwitchRow(
                title = "Desktop site",
                subtitle = "Use a desktop browser identity",
                checked = settings.desktopMode,
                onChange = onDesktopMode
            )
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = RowTextInset))
            ListRow("Bookmarks", "${bookmarkCount} saved pages", Icons.Default.Bookmark, onClick = onBookmarks)
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = RowTextInset))
            ListRow("Browsing history", "${historyCount} recent pages", Icons.Default.History, onClick = onHistory)
        }

        Spacer(Modifier.height(Spacing.xl))
        SectionHeader("VPN")
        LuminousCard {
            Text(
                text = "VPN provider required. Luminous does not include VPN servers or claim to create an encrypted tunnel.",
                color = Muted,
                style = LuminousFonts.caption
            )
        }
    }
}

private fun modeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
    ThemeMode.SYSTEM -> "System"
}

private fun modeIcon(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.LIGHT -> Icons.Default.LightMode
    ThemeMode.DARK -> Icons.Default.DarkMode
    ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
}
