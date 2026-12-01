package com.luminous.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Scrim
import com.luminous.browser.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Bottom sheet shell used by every modal surface (tabs, library, privacy, settings, about).
 *
 * Tapping the scrim dismisses; tapping the sheet content does not — the sheet is a sibling of
 * the scrim, so it is the hit target for anything inside it. The grabber and header are shared
 * so sheets feel like one surface rather than five different ones. On tablets the sheet is
 * centred and capped at [Dimens.SHEET_MAX_WIDTH] so lines stay readable.
 *
 * The sheet slides up when it appears and slides away on dismiss, within [Dimens.MOTION_SHEET].
 */
@Composable
internal fun LuminousSheet(
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var visible by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun dismiss() {
        if (!visible) return
        visible = false
        scope.launch {
            delay(Dimens.MOTION_SHEET.toLong())
            onDismiss()
        }
    }

    val slideMotion = tween<IntOffset>(Dimens.MOTION_SHEET)
    val fadeMotion = tween<Float>(Dimens.MOTION_SHEET)

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(slideMotion) { it } + fadeIn(fadeMotion),
        exit = slideOutVertically(slideMotion) { it } + fadeOut(fadeMotion)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val maxSheetHeight = maxHeight * 0.9f
            // Scrim: a sibling of the sheet, so taps inside the sheet never reach it.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { dismiss() }
                    )
            )
            Column(
                modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = Dimens.SHEET_MAX_WIDTH.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .clip(Radius.sheet)
                    .background(Panel)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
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
                    Column(Modifier.weight(1f)) {
                        Text(text = title, color = Paper, style = LuminousFonts.title)
                        if (subtitle != null) {
                            Spacer(Modifier.height(Spacing.xs))
                            Text(text = subtitle, color = Muted, style = LuminousFonts.rowDetail)
                        }
                    }
                    Spacer(Modifier.width(Spacing.md))
                    IconAction(Icons.Default.Close, "Close", onClick = { dismiss() })
                }
                content()
            }
        }
    }
}
