package com.luminous.browser.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.components.ActionPill
import com.luminous.browser.ui.components.Badge
import com.luminous.browser.ui.components.IconAction
import com.luminous.browser.ui.components.LuminousCard
import com.luminous.browser.ui.tabs.BrowserTab
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Selected
import com.luminous.browser.ui.theme.Spacing

/**
 * Tab switcher body: new-tab actions, then a responsive grid of tab cards.
 *
 * Cards show a tinted placeholder tile in place of a page preview (Luminous never captures
 * page pixels), the title, the host and a mode badge. Two columns on phones, more on tablets.
 */
@Composable
internal fun TabSwitcherContent(
    tabs: List<BrowserTab>,
    activeId: Long,
    onOpen: (BrowserTab) -> Unit,
    onClose: (BrowserTab) -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        ActionPill("New tab", Icons.Default.Add, Modifier.weight(1f), emphasised = true, onClick = onNewTab)
        ActionPill("Private tab", Icons.Default.VisibilityOff, Modifier.weight(1f), onClick = onNewPrivateTab)
    }
    Spacer(Modifier.height(Spacing.lg))
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = Modifier.heightIn(max = 480.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        items(tabs, key = { it.id }) { tab ->
            TabCard(
                tab = tab,
                active = tab.id == activeId,
                onOpen = { onOpen(tab) },
                onClose = { onClose(tab) }
            )
        }
    }
}

@Composable
private fun TabCard(
    tab: BrowserTab,
    active: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    val private = tab.privateTab
    LuminousCard(
        selected = active,
        onClick = onOpen,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(if (active) Selected else Raised)
        ) {
            Icon(
                if (private) Icons.Default.VisibilityOff else Icons.Default.Public,
                contentDescription = null,
                tint = Amber.copy(alpha = 0.9f),
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.Center)
            )
            IconAction(
                Icons.Default.Close,
                "Close tab",
                tint = Muted,
                size = 36.dp,
                modifier = Modifier.align(Alignment.TopEnd),
                onClick = onClose
            )
        }
        Column(Modifier.padding(Spacing.md)) {
            Text(
                text = tab.title.ifBlank { BrowserTab.DEFAULT_TITLE },
                color = Paper,
                style = LuminousFonts.sectionTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Dimens.SPACE_XS.dp))
            Text(
                text = tabCardDetail(tab),
                color = Muted,
                style = LuminousFonts.rowDetail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(
                    text = if (private) "PRIVATE" else "NORMAL",
                    icon = if (private) Icons.Default.VisibilityOff else null,
                    tint = if (private) AmberText else Muted
                )
                if (!tab.loaded && !tab.showsStartPage) {
                    Spacer(Modifier.weight(1f))
                    Text("Reloads on open", color = Muted, style = LuminousFonts.overline)
                }
            }
        }
    }
}

/** One quiet line under the title: host, or the state of the tab. */
internal fun tabCardDetail(tab: BrowserTab): String {
    val host = hostOf(tab.url)
    return when {
        tab.showsStartPage -> "Start page"
        host.isNotBlank() -> host
        else -> tab.url.orEmpty()
    }
}

private fun hostOf(url: String?): String {
    val host = url?.let { runCatching { Uri.parse(it).host }.getOrNull() }
    return host?.removePrefix("www.").orEmpty()
}
