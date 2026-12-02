package com.luminous.browser

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.components.BrandMark
import com.luminous.browser.ui.components.LuminousCard
import com.luminous.browser.ui.components.PrimaryButton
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
            ConsentFact("03", "Protection has limits", "Ad and tracker filters use a Brave-derived engine with EasyList, Fanboy's Annoyance, and EasyPrivacy subscriptions, cached on this device and refreshed over HTTPS when available. The list host can see your network address during updates, but Luminous does not send it your browsing URLs. WebView lacks some Brave capabilities, so filtering is not equivalent or guaranteed. If you enable Luminous DNS, Android shows a VPN indicator and the selected DNS resolver receives your domain lookups; only Luminous DNS is routed, not website traffic. Private tabs are excluded from history; WebView cookie data is shared and cleared when entering or leaving them.")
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
internal fun AboutContent() {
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
            AboutRow("Protection", "Brave-derived filter engine; WebView limitations apply")
            AboutRow("DNS", "Optional DNS-over-HTTPS for Luminous only")
            AboutRow("VPN", "DNS-only VPN; not a full traffic tunnel", divider = false)
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            "Luminous has no account, cloud sync, or analytics service. Private tabs are not saved to history, but WebView cookie storage is shared and cleared at private-tab boundaries.",
            color = Muted,
            style = LuminousFonts.caption
        )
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
