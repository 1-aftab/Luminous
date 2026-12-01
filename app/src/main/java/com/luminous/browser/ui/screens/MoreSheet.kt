package com.luminous.browser.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luminous.browser.ui.components.ListRow
import com.luminous.browser.ui.components.LuminousCard
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.Spacing

/** Dividers start where row text starts: row inset + 36 dp tile + gap. */
private val RowTextInset = Spacing.lg + 36.dp + Spacing.lg

/** The toolbar menu: library, page actions, settings, and about — as one grouped card. */
@Composable
internal fun MoreContent(
    marked: Boolean,
    hasCurrentPage: Boolean,
    onBookmarkToggle: () -> Unit,
    canGoBack: Boolean,
    canGoForward: Boolean,
    loading: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadStop: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onFind: () -> Unit,
    onCopy: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit
) {
    LuminousCard(contentPadding = PaddingValues(Spacing.sm)) {
        if (canGoBack) {
            ListRow("Back", "Previous page", Icons.Default.ArrowBack, onClick = onBack)
            MenuDivider()
        }
        if (canGoForward) {
            ListRow("Forward", "Next page", Icons.Default.ArrowForward, onClick = onForward)
            MenuDivider()
        }
        ListRow(if (loading) "Stop loading" else "Reload page", "Refresh the current website", if (loading) Icons.Default.Close else Icons.Default.Refresh, onClick = onReloadStop)
        MenuDivider()
        if (hasCurrentPage) {
            ListRow(
                if (marked) "Remove bookmark" else "Bookmark this page",
                if (marked) "Remove from saved pages" else "Save the current page on this device",
                if (marked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                onClick = onBookmarkToggle
            )
            MenuDivider()
        }
        ListRow("Bookmarks", "Saved pages", Icons.Default.Bookmark, onClick = onBookmarks)
        MenuDivider()
        ListRow("History", "Recently visited", Icons.Default.History, onClick = onHistory)
        MenuDivider()
        ListRow("Find in page", "Search this website", Icons.Default.FindInPage, onClick = onFind)
        MenuDivider()
        ListRow("Copy address", "Copy current page URL", Icons.Default.ContentCopy, onClick = onCopy)
        MenuDivider()
        ListRow("Settings", "Privacy and browser preferences", Icons.Default.Settings, onClick = onSettings)
        MenuDivider()
        ListRow("About Luminous", "What this browser does and does not do", Icons.Default.Info, onClick = onAbout)
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        color = Line,
        thickness = Dimens.HAIRLINE.dp,
        modifier = Modifier.padding(start = RowTextInset)
    )
}
