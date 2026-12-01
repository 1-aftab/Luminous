package com.luminous.browser.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminous.browser.ui.components.IconAction
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Ink
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Spacing

/** Persistent bottom dock: one address/search field and only the four primary controls. */
@Composable
internal fun BrowserBottomDock(
    address: String,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    secure: Boolean,
    privateMode: Boolean,
    tabCount: Int,
    loading: Boolean,
    progress: Float,
    onSettings: () -> Unit,
    onPrivacy: () -> Unit,
    onTabs: () -> Unit,
    onMore: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(Ink)) {
        AnimatedVisibility(visible = loading) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.onBackground,
                trackColor = Line,
                strokeCap = StrokeCap.Round
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            AddressField(
                address = address,
                onAddressChange = onAddressChange,
                onSubmit = onSubmit,
                onClear = onClear,
                secure = secure,
                privateMode = privateMode
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconAction(Icons.Default.Settings, "Settings", onClick = onSettings)
                IconAction(Icons.Default.Shield, "Privacy protection", onClick = onPrivacy)
                Box {
                    IconAction(Icons.Default.Tab, "Tabs: $tabCount", onClick = onTabs)
                    if (tabCount > 0) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 3.dp)
                                .size(15.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tabCount.coerceAtMost(99).toString(), color = Ink, fontSize = 9.sp, lineHeight = 10.sp)
                        }
                    }
                }
                IconAction(Icons.Default.MoreHoriz, "More options", onClick = onMore)
            }
        }
    }
}

@Composable
private fun AddressField(
    address: String,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    secure: Boolean,
    privateMode: Boolean
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val foreground = MaterialTheme.colorScheme.onBackground
    Row(
        Modifier.fillMaxWidth().height(Dimens.ADDRESS_FIELD_HEIGHT.dp).clip(Radius.md)
            .background(Panel)
            .border(Dimens.HAIRLINE.dp, if (focused) foreground else Line, Radius.md)
            .padding(start = Spacing.md, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val glyph = when {
            secure -> Icons.Default.Lock
            privateMode -> Icons.Default.VisibilityOff
            else -> Icons.Default.Search
        }
        Icon(glyph, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = address,
            onValueChange = onAddressChange,
            modifier = Modifier.weight(1f).padding(horizontal = Spacing.sm),
            singleLine = true,
            textStyle = TextStyle(color = Paper, fontSize = 15.sp, lineHeight = 20.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }, onSearch = { onSubmit() }),
            interactionSource = interaction,
            cursorBrush = SolidColor(foreground),
            decorationBox = { inner ->
                if (address.isEmpty()) Text("Search or enter address", color = Muted, style = LuminousFonts.body, maxLines = 1)
                inner()
            }
        )
        if (address.isNotEmpty()) {
            IconAction(Icons.Default.Close, "Clear address", size = 38.dp, onClick = onClear)
        } else {
            IconAction(Icons.Default.ArrowForward, "Go", size = 38.dp, tint = foreground, onClick = onSubmit)
        }
    }
}

/** Compact inline search for the current page, shown above the persistent bottom dock. */
@Composable
internal fun FindBar(
    value: String,
    onValueChange: (String) -> Unit,
    onFind: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.clip(Radius.md).background(Panel).border(Dimens.HAIRLINE.dp, Line, Radius.md)
            .padding(start = Spacing.md, end = Spacing.xs, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.FindInPage, contentDescription = null, tint = Muted, modifier = Modifier.size(Dimens.ICON_MD.dp))
        Spacer(Modifier.width(Spacing.sm))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.widthIn(min = 110.dp, max = 200.dp),
            singleLine = true,
            textStyle = TextStyle(color = Paper, fontSize = 13.sp, lineHeight = 18.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onFind(value) }),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("Find in page", color = Muted, style = LuminousFonts.rowDetail)
                inner()
            }
        )
        IconAction(Icons.Default.Search, "Find", size = 36.dp, onClick = { onFind(value) })
        IconAction(Icons.Default.Close, "Close find", size = 36.dp, onClick = onClose)
    }
}
