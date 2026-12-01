package com.luminous.browser.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminous.browser.ui.components.IconAction
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Ink
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Shield
import com.luminous.browser.ui.theme.Spacing

/**
 * Browsing screen chrome: address pill, protection/tab/menu controls and the page progress hairline.
 *
 * Every control here is an existing one; only the presentation changed.
 */
@Composable
internal fun BrowserTopBar(
    address: String,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    secure: Boolean,
    privateMode: Boolean,
    showsStartPage: Boolean,
    marked: Boolean,
    onBookmarkToggle: () -> Unit,
    tabCount: Int,
    onTabs: () -> Unit,
    onPrivacy: () -> Unit,
    onMenu: () -> Unit,
    loading: Boolean,
    progress: Float
) {
    Column(Modifier.fillMaxWidth().background(Ink)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.md, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AddressField(
                address = address,
                onAddressChange = onAddressChange,
                onSubmit = onSubmit,
                onClear = onClear,
                secure = secure,
                privateMode = privateMode,
                showsStartPage = showsStartPage,
                marked = marked,
                onBookmarkToggle = onBookmarkToggle,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Spacing.xs))
            IconAction(Icons.Default.Shield, "Privacy protection", tint = AmberText, onClick = onPrivacy)
            Box {
                IconAction(
                    Icons.Default.Tab,
                    "Tabs: $tabCount",
                    tint = Paper,
                    container = Raised,
                    onClick = onTabs
                )
                TabCountBadge(tabCount, Modifier.align(Alignment.TopEnd))
            }
            IconAction(Icons.Default.MoreVert, "Menu", onClick = onMenu)
        }
        AnimatedVisibility(visible = loading) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Amber,
                trackColor = Line,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

/** Combined address / search field: lock or search glyph, text, clear or bookmark control. */
@Composable
private fun AddressField(
    address: String,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    secure: Boolean,
    privateMode: Boolean,
    showsStartPage: Boolean,
    marked: Boolean,
    onBookmarkToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(
        targetValue = if (focused) Amber else Line,
        animationSpec = tween(Dimens.MOTION_FAST),
        label = "addressBorder"
    )
    Row(
        modifier
            .height(Dimens.ADDRESS_FIELD_HEIGHT.dp)
            .clip(Radius.md)
            .background(Panel)
            .border(Dimens.HAIRLINE.dp, border, Radius.md)
            .padding(start = Spacing.md, end = Dimens.SPACE_XS.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val leading = when {
            secure -> Icons.Default.Lock
            privateMode -> Icons.Default.VisibilityOff
            else -> Icons.Default.Search
        }
        val leadingTint = when {
            secure -> Shield
            privateMode -> AmberText
            else -> Muted
        }
        Icon(leading, contentDescription = null, tint = leadingTint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Spacing.sm))
        BasicTextField(
            value = address,
            onValueChange = onAddressChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(color = Paper, fontSize = 14.sp, lineHeight = 18.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            interactionSource = interaction,
            cursorBrush = SolidColor(Amber),
            decorationBox = { inner ->
                if (address.isEmpty()) {
                    Text("Search or enter address", color = Muted, style = LuminousFonts.body, maxLines = 1)
                }
                inner()
            }
        )
        if (address.isNotEmpty()) {
            IconAction(Icons.Default.Close, "Clear address", size = 36.dp, onClick = onClear)
        } else if (!showsStartPage) {
            IconAction(
                if (marked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                "Bookmark page",
                tint = if (marked) Amber else Muted,
                size = 36.dp,
                onClick = onBookmarkToggle
            )
        }
    }
}

/** Open-tab counter on the tabs control. Hidden for zero so the glyph stays clean. */
@Composable
private fun TabCountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier
            .padding(top = 5.dp, end = 5.dp)
            .height(16.dp)
            .widthIn(min = 16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Amber)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.coerceAtMost(99).toString(),
            color = OnAmber,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Floating navigation pill under the page: back, forward, reload/stop, home, share.
 * Disabled controls dim rather than vanish so the bar never reflows.
 */
@Composable
internal fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    loading: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadStop: () -> Unit,
    onHome: () -> Unit,
    onShare: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(Dimens.ELEVATION_FLOATING.dp, Radius.lg)
                .clip(Radius.lg)
                .background(Panel)
                .border(Dimens.HAIRLINE.dp, Line, Radius.lg)
                .padding(horizontal = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconAction(Icons.Default.ArrowBack, "Back", enabled = canGoBack, onClick = onBack)
            IconAction(Icons.Default.ArrowForward, "Forward", enabled = canGoForward, onClick = onForward)
            IconAction(
                if (loading) Icons.Default.Close else Icons.Default.Refresh,
                if (loading) "Stop loading" else "Reload",
                onClick = onReloadStop
            )
            IconAction(Icons.Default.Home, "Home", onClick = onHome)
            IconAction(Icons.Default.Share, "Share page", onClick = onShare)
        }
    }
}

/** Find-in-page bar: a compact floating pill anchored by the caller. */
@Composable
internal fun FindBar(
    value: String,
    onValueChange: (String) -> Unit,
    onFind: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .shadow(Dimens.ELEVATION_FLOATING.dp, Radius.md)
            .clip(Radius.md)
            .background(Panel)
            .border(Dimens.HAIRLINE.dp, Line, Radius.md)
            .padding(start = Spacing.md, end = Dimens.SPACE_XS.dp, top = Dimens.SPACE_XS.dp, bottom = Dimens.SPACE_XS.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.FindInPage, contentDescription = null, tint = Amber, modifier = Modifier.size(Dimens.ICON_MD.dp))
        Spacer(Modifier.width(Spacing.sm))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.widthIn(min = 110.dp, max = 200.dp),
            singleLine = true,
            textStyle = TextStyle(color = Paper, fontSize = 13.sp, lineHeight = 18.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onFind(value) }),
            cursorBrush = SolidColor(Amber),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("Find in page", color = Muted, style = LuminousFonts.rowDetail)
                inner()
            }
        )
        IconAction(Icons.Default.Search, "Find", size = 36.dp, onClick = { onFind(value) })
        IconAction(Icons.Default.Close, "Close find", size = 36.dp, onClick = onClose)
    }
}
