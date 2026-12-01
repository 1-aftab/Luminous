package com.luminous.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luminous.browser.data.Bookmark
import com.luminous.browser.data.HistoryEntry
import com.luminous.browser.ui.components.EmptyState
import com.luminous.browser.ui.components.IconAction
import com.luminous.browser.ui.components.ListRow
import com.luminous.browser.ui.components.SectionHeader
import com.luminous.browser.ui.components.TonalButton
import com.luminous.browser.ui.components.Tone
import com.luminous.browser.ui.theme.Danger
import com.luminous.browser.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Bookmarks: a stack of card rows, or an explanation when nothing is saved yet. */
@Composable
internal fun BookmarksContent(
    bookmarks: List<Bookmark>,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    if (bookmarks.isEmpty()) {
        EmptyState(
            icon = Icons.Default.BookmarkBorder,
            title = "No saved pages yet",
            message = "Pages you bookmark appear here and stay on this device."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.heightIn(max = 480.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        items(bookmarks, key = { it.url }) { item ->
            ListRow(
                title = item.title,
                detail = item.url,
                icon = Icons.Default.Bookmark,
                onClick = { onOpen(item.url) },
                card = true,
                trailing = {
                    IconAction(Icons.Default.DeleteOutline, "Remove bookmark", tint = Danger) {
                        onRemove(item.url)
                    }
                }
            )
        }
    }
}

/** History: rows grouped under day headings, newest first, with the existing clear action. */
@Composable
internal fun HistoryContent(
    history: List<HistoryEntry>,
    onOpen: (String) -> Unit,
    onClear: () -> Unit
) {
    if (history.isEmpty()) {
        EmptyState(
            icon = Icons.Default.History,
            title = "No history yet",
            message = "Pages you visit in normal tabs appear here. Private tabs are never recorded."
        )
        return
    }
    // History arrives newest-first; grouping keeps that order and yields one heading per day.
    val groups = remember(history) { history.groupBy { historyDayLabel(it.visitedAt) } }
    LazyColumn(
        modifier = Modifier.heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        groups.forEach { (day, entries) ->
            item(key = "day:${entries.first().id}") {
                SectionHeader(day, Modifier.padding(top = Spacing.sm))
            }
            items(entries, key = { it.id }) { entry ->
                ListRow(
                    title = entry.title,
                    detail = entry.url,
                    icon = Icons.Default.History,
                    onClick = { onOpen(entry.url) },
                    card = true
                )
            }
        }
    }
    Spacer(Modifier.height(Spacing.lg))
    TonalButton(
        text = "Clear browsing history",
        icon = Icons.Default.DeleteOutline,
        tone = Tone.Danger,
        onClick = onClear
    )
}

/**
 * Day heading for a visit timestamp: "Today", "Yesterday", or the full weekday and date.
 * Pure so it can be unit tested with fixed clocks.
 */
internal fun historyDayLabel(
    visitedAt: Long,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): String {
    val day = Instant.ofEpochMilli(visitedAt).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    }
}
