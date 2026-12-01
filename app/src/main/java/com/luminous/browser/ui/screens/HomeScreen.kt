package com.luminous.browser.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminous.browser.ui.components.Badge
import com.luminous.browser.ui.components.BrandMark
import com.luminous.browser.ui.components.IconTile
import com.luminous.browser.ui.components.LuminousCard
import com.luminous.browser.ui.components.SectionHeader
import com.luminous.browser.ui.components.Wordmark
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/**
 * Home / new tab: brand, a prominent search field, and the on-device library.
 *
 * Copy and actions are the existing ones; this is the Pearl & Gold presentation of them.
 */
@Composable
internal fun HomeScreen(
    privateMode: Boolean,
    engineLabel: String,
    bookmarkCount: Int,
    historyCount: Int,
    onSearch: (String) -> Unit,
    onEngine: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val submit: () -> Unit = { onSearch(query); keyboard?.hide() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Spacing.xxl)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = Dimens.CONTENT_MAX_WIDTH.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            Spacer(Modifier.height(Spacing.xxl + Spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(Modifier.size(32.dp))
                Spacer(Modifier.width(Spacing.md))
                Wordmark()
                Spacer(Modifier.weight(1f))
                Badge(
                    text = if (privateMode) "PRIVATE" else "BROWSER",
                    icon = if (privateMode) Icons.Default.VisibilityOff else null,
                    tint = if (privateMode) AmberText else Muted
                )
            }
            Spacer(Modifier.height(Spacing.xxxl + Spacing.xxl))
            Text(
                text = if (privateMode) "PRIVATE SESSION" else "A QUIETER START",
                color = AmberText,
                style = LuminousFonts.overline
            )
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = if (privateMode) "A little room\nto explore." else "The web,\nwithout the noise.",
                color = Paper,
                style = LuminousFonts.display
            )
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = if (privateMode) {
                    "This tab is kept out of your local history."
                } else {
                    "No feed to catch up on. Just a place to go where you meant to."
                },
                color = Muted,
                style = LuminousFonts.body,
                modifier = Modifier.widthIn(max = 340.dp)
            )
            Spacer(Modifier.height(Spacing.xxl + Spacing.lg))

            HomeSearchField(query, onValueChange = { query = it }, onSubmit = submit)

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SEARCH WITH", color = Muted, style = LuminousFonts.overline)
                Spacer(Modifier.width(Spacing.sm))
                EngineChip(engineLabel, onClick = onEngine)
                Spacer(Modifier.weight(1f))
            }

            Spacer(Modifier.height(Spacing.xxxl))
            SectionHeader(
                title = "YOUR LIBRARY",
                trailing = { Text("ON THIS DEVICE", color = Muted, style = LuminousFonts.overline) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                LibraryTile(
                    title = "Saved pages",
                    detail = "Bookmarks and collections",
                    icon = Icons.Default.BookmarkBorder,
                    count = bookmarkCount,
                    modifier = Modifier.weight(1f),
                    onClick = onBookmarks
                )
                LibraryTile(
                    title = "Recently visited",
                    detail = "Your non-private history",
                    icon = Icons.Default.History,
                    count = historyCount,
                    modifier = Modifier.weight(1f),
                    onClick = onHistory
                )
            }
            Spacer(Modifier.height(Spacing.xxxl))
            Text(
                text = "No feed  ·  No account  ·  No Luminous analytics",
                color = Muted,
                style = LuminousFonts.caption
            )
            Spacer(Modifier.height(Spacing.xxl))
        }
    }
}

/** The prominent search/address field. Gold focus ring, gold cursor, ink text. */
@Composable
private fun HomeSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(
        targetValue = if (focused) Amber else Line,
        animationSpec = tween(Dimens.MOTION_FAST),
        label = "homeSearchBorder"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(Radius.md)
            .background(Panel)
            .border(Dimens.HAIRLINE.dp, border, Radius.md)
            .padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = Amber, modifier = Modifier.size(Dimens.ICON_LG.dp))
        Spacer(Modifier.width(Spacing.md))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(color = Paper, fontSize = 15.sp, lineHeight = 20.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            interactionSource = interaction,
            cursorBrush = SolidColor(Amber),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text("Search or enter address", color = Muted, style = LuminousFonts.body)
                }
                inner()
            }
        )
        if (value.isNotEmpty()) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Amber)
                    .clickable(onClick = onSubmit),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = "Search",
                    tint = OnAmber,
                    modifier = Modifier.size(Dimens.ICON_MD.dp)
                )
            }
        }
    }
}

/** "DuckDuckGo ⌄" — tappable, opens the search-engine picker. */
@Composable
private fun EngineChip(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(Radius.xs)
            .background(Raised)
            .clickable(onClick = onClick)
            .padding(start = Spacing.md, end = Spacing.sm, top = Spacing.xs + 2.dp, bottom = Spacing.xs + 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Paper, style = LuminousFonts.action)
        Icon(Icons.Default.ExpandMore, contentDescription = null, tint = AmberText, modifier = Modifier.size(Dimens.ICON_MD.dp))
    }
}

@Composable
private fun LibraryTile(
    title: String,
    detail: String,
    icon: ImageVector,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    LuminousCard(modifier = modifier, onClick = onClick, elevated = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, size = 40.dp)
            Spacer(Modifier.weight(1f))
            Text(
                text = count.toString(),
                color = AmberText,
                style = LuminousFonts.stat
            )
        }
        Spacer(Modifier.height(Spacing.md))
        Text(title, color = Paper, style = LuminousFonts.sectionTitle)
        Spacer(Modifier.height(Dimens.SPACE_XS.dp))
        Text(detail, color = Muted, style = LuminousFonts.rowDetail)
    }
}
