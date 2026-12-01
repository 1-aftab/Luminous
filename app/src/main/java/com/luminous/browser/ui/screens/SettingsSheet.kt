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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.luminous.browser.data.BrowserSettings
import com.luminous.browser.privacy.DnsProvider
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
 * Settings, grouped by appearance, privacy and browser options.
 *
 * The entries are the existing ones plus the theme selector, which persists through the same
 * DataStore preferences as every other setting.
 */
@Composable
internal fun SettingsContent(
    settings: BrowserSettings,
    themeMode: ThemeMode,
    dnsProvider: DnsProvider,
    bookmarkCount: Int,
    historyCount: Int,
    onThemeMode: (ThemeMode) -> Unit,
    onDnsProvider: (DnsProvider) -> Unit,
    onOpenDnsSettings: () -> Unit,
    onCopyDnsHostname: () -> Unit,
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
            Text("Choose a black or white interface.", color = Muted, style = LuminousFonts.rowDetail)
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
                subtitle = "EasyList network and page-element filters",
                checked = settings.adBlocking,
                onChange = onAdBlocking
            )
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = RowTextInset))
            SwitchRow(
                title = "Tracker protection",
                subtitle = "EasyPrivacy tracker filters",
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
        SectionHeader("DNS · DEVICE-WIDE")
        LuminousCard(contentPadding = PaddingValues(0.dp)) {
            DnsProvider.entries.forEachIndexed { index, provider ->
                ListRow(
                    title = provider.title,
                    detail = "${provider.hostname} · ${provider.detail}",
                    icon = Icons.Default.Dns,
                    onClick = { onDnsProvider(provider) },
                    trailing = {
                        RadioButton(
                            selected = dnsProvider == provider,
                            onClick = { onDnsProvider(provider) }
                        )
                    },
                    chevron = false
                )
                if (index < DnsProvider.entries.lastIndex) {
                    HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = RowTextInset))
                }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = "Selecting a provider here does not change DNS by itself. Android Private DNS is shared by other apps; copy this hostname and apply it in Android settings. A different resolver may help only with DNS-based blocks, not all network or regional restrictions.",
            color = Muted,
            style = LuminousFonts.caption
        )
        Spacer(Modifier.height(Spacing.sm))
        TonalButton(
            text = "Copy ${dnsProvider.hostname}",
            icon = Icons.Default.ContentCopy,
            onClick = onCopyDnsHostname
        )
        Spacer(Modifier.height(Spacing.sm))
        TonalButton(
            text = "Open Android Private DNS settings",
            icon = Icons.Default.Settings,
            onClick = onOpenDnsSettings
        )

        Spacer(Modifier.height(Spacing.xl))
        SectionHeader("VPN")
        LuminousCard {
            Text(
                text = "A VPN needs a real operator and an exit server. Luminous includes neither, so it cannot provide a free VPN on its own. You can install a provider's free-tier VPN app or self-host WireGuard on a spare device at home (requires setup and an internet-reachable endpoint, and uses your home connection as the exit). Free services may have limits and their own privacy policies; Luminous will not claim a tunnel is active unless one is actually connected.",
                color = Muted,
                style = LuminousFonts.caption
            )
        }
    }
}

private fun modeLabel(mode: ThemeMode): String = mode.stored

private fun modeIcon(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.WHITE -> Icons.Default.LightMode
    ThemeMode.BLACK -> Icons.Default.DarkMode
}
