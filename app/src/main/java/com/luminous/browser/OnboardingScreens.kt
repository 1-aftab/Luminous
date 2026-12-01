package com.luminous.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminous.browser.ui.components.BrandMark
import com.luminous.browser.ui.components.LuminousCard
import com.luminous.browser.ui.components.PrimaryButton
import com.luminous.browser.ui.components.SecondaryButton
import com.luminous.browser.ui.components.Wordmark
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.AmberText
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Ink
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.OnAmber
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Radius
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Spacing

/** Shared page frame: canvas, system-bar insets, scroll, and a readable measure on tablets. */
@Composable
private fun OnboardingFrame(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xxl)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = Dimens.CONTENT_MAX_WIDTH.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            content()
        }
    }
}

@Composable
private fun BrandHeader(trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        BrandMark(Modifier.size(32.dp))
        Spacer(Modifier.width(Spacing.md))
        Wordmark()
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

@Composable
internal fun ConsentScreen(onContinue: () -> Unit) {
    var acknowledged by remember { mutableStateOf(false) }
    OnboardingFrame {
        Spacer(Modifier.height(Spacing.xxl + Spacing.sm))
        BrandHeader()
        Spacer(Modifier.height(Spacing.xxxl + Spacing.xxl))
        Text("BEFORE YOU BROWSE", color = AmberText, style = LuminousFonts.overline)
        Spacer(Modifier.height(Spacing.md))
        Text("A clear view\nof your privacy.", color = Paper, style = LuminousFonts.display)
        Spacer(Modifier.height(Spacing.md))
        Text("No vague promises. Here's what happens when you use Luminous.", color = Muted, style = LuminousFonts.body)
        Spacer(Modifier.height(Spacing.xxl + Spacing.lg))
        LuminousCard(contentPadding = PaddingValues(Spacing.lg)) {
            ConsentFact("01", "Websites can see your request", "The site you visit receives a connection from your device. Search providers receive searches you submit.")
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(vertical = Spacing.lg))
            ConsentFact("02", "Your browser data stays local", "Bookmarks and regular history are stored on this device. Luminous has no account, cloud sync, or analytics service.")
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(vertical = Spacing.lg))
            ConsentFact("03", "Protection has limits", "Ad and tracker filtering uses a small built-in list, not a complete or automatically updated blocklist. Private tabs are excluded from history; WebView cookie data is shared and cleared when entering or leaving them.")
        }
        Spacer(Modifier.height(Spacing.xl))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(Radius.sm)
                .toggleable(
                    value = acknowledged,
                    role = Role.Checkbox,
                    onValueChange = { acknowledged = it }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = acknowledged,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = Amber,
                    uncheckedColor = Muted,
                    checkmarkColor = OnAmber
                )
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                "I understand that websites and search providers receive the requests I send.",
                color = Paper,
                style = LuminousFonts.caption
            )
        }
        Spacer(Modifier.height(Spacing.lg))
        PrimaryButton(text = "Continue", enabled = acknowledged, onClick = onContinue)
        Spacer(Modifier.height(Spacing.xxxl))
    }
}

@Composable
private fun ConsentFact(number: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            number,
            color = AmberText,
            style = LuminousFonts.overline,
            modifier = Modifier.width(34.dp).padding(top = 3.dp)
        )
        Column {
            Text(title, color = Paper, style = LuminousFonts.sectionTitle)
            Spacer(Modifier.height(Dimens.SPACE_XS.dp))
            Text(body, color = Muted, style = LuminousFonts.caption)
        }
    }
}

@Composable
internal fun TutorialScreen(step: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    var searchText by remember(step) { mutableStateOf("") }
    var didSearch by remember(step) { mutableStateOf(false) }
    var tabCount by remember(step) { mutableIntStateOf(1) }
    var protection by remember(step) { mutableStateOf(true) }
    var didToggleProtection by remember(step) { mutableStateOf(false) }
    var saved by remember(step) { mutableStateOf(false) }

    val titles = listOf("Find your way in.", "Keep a few places open.", "See what the shield does.", "Save what matters.")
    val descriptions = listOf(
        "The address field is also search. Type a phrase or a web address; your chosen search provider handles searches.",
        "The tab count opens your tab switcher. Private tabs stay out of local history and clear WebView cookie data when entered or left.",
        "The shield controls this browser's local starter filters. They block some known domains, not every ad or tracker.",
        "Use the bookmark control to save a page. Regular visits appear in history; private-tab visits do not."
    )
    val icon = when (step) {
        0 -> Icons.Default.Search
        1 -> Icons.Default.Tab
        2 -> Icons.Default.Shield
        else -> Icons.Default.BookmarkBorder
    }
    val canAdvance = when (step) {
        0 -> didSearch
        1 -> tabCount > 1
        2 -> didToggleProtection
        else -> saved
    }

    OnboardingFrame {
        Spacer(Modifier.height(Spacing.xl))
        BrandHeader(trailing = {
            Text(
                "SKIP",
                color = Muted,
                style = LuminousFonts.overline,
                modifier = Modifier.clickable(onClick = onSkip).padding(Spacing.sm)
            )
        })
        Spacer(Modifier.height(Spacing.xxxl))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SPACE_XS.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(4) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (index <= step) Amber else Raised)
                )
            }
        }
        Spacer(Modifier.height(Spacing.xxl + Spacing.xl))
        Text("${(step + 1).toString().padStart(2, '0')}  /  04", color = AmberText, style = LuminousFonts.overline)
        Spacer(Modifier.height(Spacing.md))
        Text(titles[step], color = Paper, style = LuminousFonts.display)
        Spacer(Modifier.height(Spacing.md))
        Text(descriptions[step], color = Muted, style = LuminousFonts.body)
        Spacer(Modifier.height(Spacing.xxl + Spacing.xl))
        LuminousCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = Amber, modifier = Modifier.size(Dimens.ICON_MD.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text("TRY IT", color = Muted, style = LuminousFonts.overline)
            }
            Spacer(Modifier.height(Spacing.lg))
            when (step) {
                0 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = searchText,
                            onValueChange = { searchText = it; didSearch = false },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            textStyle = TextStyle(color = Paper, fontSize = 14.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { didSearch = searchText.isNotBlank() }),
                            decorationBox = { inner ->
                                if (searchText.isEmpty()) Text("Type a sample search", color = Muted, style = LuminousFonts.rowDetail)
                                inner()
                            }
                        )
                        Text(
                            "GO",
                            color = AmberText,
                            style = LuminousFonts.overline,
                            modifier = Modifier.clickable { didSearch = searchText.isNotBlank() }.padding(Spacing.sm)
                        )
                    }
                    if (didSearch) {
                        Text(
                            "That's the flow — choose a provider in the browser settings.",
                            color = AmberText,
                            style = LuminousFonts.caption,
                            modifier = Modifier.padding(top = Spacing.md)
                        )
                    }
                }
                1 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Open tabs", color = Paper, style = LuminousFonts.sectionTitle, modifier = Modifier.weight(1f))
                        Text("$tabCount", color = Muted, style = LuminousFonts.sectionTitle, modifier = Modifier.padding(end = Spacing.lg))
                        SecondaryButton(if (tabCount > 1) "Private tab added" else "Add private tab", onClick = { tabCount = 2 })
                    }
                    if (tabCount > 1) {
                        Text(
                            "Private tab opened · not in local history",
                            color = AmberText,
                            style = LuminousFonts.caption,
                            modifier = Modifier.padding(top = Spacing.md)
                        )
                    }
                }
                2 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (protection) "Local filters on" else "Local filters off",
                            color = Paper,
                            style = LuminousFonts.sectionTitle,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = protection,
                            onCheckedChange = { protection = it; didToggleProtection = true },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = Amber,
                                checkedThumbColor = OnAmber,
                                checkedBorderColor = Amber,
                                uncheckedTrackColor = Raised,
                                uncheckedThumbColor = Muted,
                                uncheckedBorderColor = Line
                            )
                        )
                    }
                    if (didToggleProtection) {
                        Text(
                            "Try the shield in the browser toolbar for the same controls.",
                            color = AmberText,
                            style = LuminousFonts.caption,
                            modifier = Modifier.padding(top = Spacing.md)
                        )
                    }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = if (saved) Amber else Muted)
                        Spacer(Modifier.width(Spacing.md))
                        Text(
                            if (saved) "Saved to bookmarks" else "A page worth keeping",
                            color = Paper,
                            style = LuminousFonts.sectionTitle,
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryButton(if (saved) "Saved" else "Save", onClick = { saved = !saved })
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.xxxl))
        PrimaryButton(
            text = if (step == 3) "Finish tour" else "Next",
            enabled = canAdvance,
            trailingIcon = Icons.Default.ArrowForward,
            onClick = onNext
        )
        Spacer(Modifier.height(Spacing.sm))
    }
}

@Composable
internal fun AboutContent(onTour: () -> Unit) {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "unknown" }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(44.dp))
            Spacer(Modifier.width(Spacing.lg))
            Column {
                Text("Luminous", color = Paper, style = LuminousFonts.title)
                Text("Browse beyond the noise.", color = Muted, style = LuminousFonts.rowDetail)
            }
        }
        Spacer(Modifier.height(Spacing.xl))
        LuminousCard(contentPadding = PaddingValues(Spacing.lg)) {
            AboutRow("Version", version)
            AboutRow("Built on", "Android System WebView · Jetpack Compose")
            AboutRow("Search", "DuckDuckGo, Google, Bing, or Brave Search")
            AboutRow("Local data", "Bookmarks and non-private history stay on this device")
            AboutRow("Network", "Websites and search providers receive the requests you send")
            AboutRow("Protection", "Small built-in filter list; not a complete blocker")
            AboutRow("VPN", "No provider or VPN tunnel is included", divider = false)
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            "Luminous has no account, cloud sync, or analytics service. Private tabs are not saved to history, but WebView cookie storage is shared and cleared at private-tab boundaries.",
            color = Muted,
            style = LuminousFonts.caption
        )
        Spacer(Modifier.height(Spacing.lg))
        SecondaryButton("Take the interactive tour", onClick = onTour)
    }
}

@Composable
private fun AboutRow(label: String, detail: String, divider: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.md), verticalAlignment = Alignment.Top) {
        Text(
            label.uppercase(),
            color = AmberText,
            style = LuminousFonts.overline,
            modifier = Modifier.width(92.dp).padding(top = 2.dp)
        )
        Text(detail, color = Paper, style = LuminousFonts.rowDetail, modifier = Modifier.weight(1f))
    }
    if (divider) HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp)
}
