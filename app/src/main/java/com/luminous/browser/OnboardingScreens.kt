package com.luminous.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ConsentScreen(onContinue: () -> Unit) {
    var acknowledged by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 27.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(30.dp))
            Spacer(Modifier.width(11.dp))
            Text("LUMINOUS", color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        }
        Spacer(Modifier.height(58.dp))
        Text("BEFORE YOU BROWSE", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        Spacer(Modifier.height(14.dp))
        Text("A clear view\nof your privacy.", color = Paper, fontSize = 35.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light, letterSpacing = (-.8).sp)
        Spacer(Modifier.height(15.dp))
        Text("No vague promises. Here's what happens when you use Luminous.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(29.dp))
        ConsentFact("01", "Websites can see your request", "The site you visit receives a connection from your device. Search providers receive searches you submit.")
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 15.dp))
        ConsentFact("02", "Your browser data stays local", "Bookmarks and regular history are stored on this device. Luminous has no account, cloud sync, or analytics service.")
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 15.dp))
        ConsentFact("03", "Protection has limits", "Ad and tracker filtering uses a small built-in list, not a complete or automatically updated blocklist. Private tabs are excluded from history; WebView cookie data is shared and cleared when entering or leaving them.")
        Spacer(Modifier.height(19.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = acknowledged, onCheckedChange = { acknowledged = it })
            Spacer(Modifier.width(6.dp))
            Text("I understand that websites and search providers receive the requests I send.", color = Paper, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onContinue,
            enabled = acknowledged,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink, disabledContainerColor = Raised, disabledContentColor = Muted)
        ) { Text("Continue", fontWeight = FontWeight.SemiBold, letterSpacing = .2.sp) }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun ConsentFact(number: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(number, color = Accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.width(34.dp).padding(top = 3.dp))
        Column {
            Text(title, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(5.dp))
            Text(body, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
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

    Column(
        Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 26.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text("QUICK TOUR", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.8.sp)
            Spacer(Modifier.weight(1f))
            Text("SKIP", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp, modifier = Modifier.clickable(onClick = onSkip).padding(8.dp))
        }
        Spacer(Modifier.height(35.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(4) { index ->
                Box(Modifier.weight(1f).height(2.dp).background(if (index <= step) Accent else Line))
            }
        }
        Spacer(Modifier.height(32.dp))
        Text("${(step + 1).toString().padStart(2, '0')}  /  04", color = Accent, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(12.dp))
        Text(titles[step], color = Paper, fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight.Light, letterSpacing = (-.6).sp)
        Spacer(Modifier.height(12.dp))
        Text(descriptions[step], color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(28.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(15.dp)).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Text("TRY IT", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp)
            }
            Spacer(Modifier.height(17.dp))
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
                            decorationBox = { inner -> if (searchText.isEmpty()) Text("Type a sample search", color = Muted, fontSize = 13.sp); inner() }
                        )
                        Text("GO", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.clickable { didSearch = searchText.isNotBlank() }.padding(8.dp))
                    }
                    if (didSearch) Text("That's the flow — choose a provider in the browser settings.", color = Accent, fontSize = 11.sp, modifier = Modifier.padding(top = 13.dp))
                }
                1 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Open tabs", color = Paper, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("$tabCount", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(end = 14.dp))
                        OutlinedButton(onClick = { tabCount = 2 }, shape = RoundedCornerShape(10.dp)) { Text(if (tabCount > 1) "Private tab added" else "Add private tab", color = Accent, fontSize = 11.sp) }
                    }
                    if (tabCount > 1) Text("Private tab opened · not in local history", color = Accent, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
                }
                2 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (protection) "Local filters on" else "Local filters off", color = Paper, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = protection, onCheckedChange = { protection = it; didToggleProtection = true })
                    }
                    if (didToggleProtection) Text("Try the shield in the browser toolbar for the same controls.", color = Accent, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BookmarkBorder, null, tint = if (saved) Accent else Muted)
                        Spacer(Modifier.width(10.dp))
                        Text(if (saved) "Saved to bookmarks" else "A page worth keeping", color = Paper, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { saved = !saved }, shape = RoundedCornerShape(10.dp)) { Text(if (saved) "Saved" else "Save", color = Accent, fontSize = 11.sp) }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onNext,
            enabled = canAdvance,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink, disabledContainerColor = Raised, disabledContentColor = Muted)
        ) {
            Text(if (step == 3) "Finish tour" else "Next", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(9.dp))
            Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun AboutContent(onTour: () -> Unit) {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "unknown" }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(42.dp))
            Spacer(Modifier.width(13.dp))
            Column {
                Text("Luminous", color = Paper, fontSize = 19.sp, fontWeight = FontWeight.Medium)
                Text("Browse beyond the noise.", color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = Line)
        AboutRow("Version", version)
        AboutRow("Built on", "Android System WebView · Jetpack Compose")
        AboutRow("Search", "DuckDuckGo, Google, Bing, or Brave Search")
        AboutRow("Local data", "Bookmarks and non-private history stay on this device")
        AboutRow("Network", "Websites and search providers receive the requests you send")
        AboutRow("Protection", "Small built-in filter list; not a complete blocker")
        AboutRow("VPN", "No provider or VPN tunnel is included")
        Spacer(Modifier.height(8.dp))
        Text("Luminous has no account, cloud sync, or analytics service. Private tabs are not saved to history, but WebView cookie storage is shared and cleared at private-tab boundaries.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onTour, shape = RoundedCornerShape(11.dp)) { Text("Take the interactive tour", color = Accent) }
    }
}

@Composable
private fun AboutRow(label: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.Top) {
        Text(label.uppercase(), color = Accent, fontSize = 9.sp, letterSpacing = 1.2.sp, modifier = Modifier.width(86.dp).padding(top = 2.dp))
        Text(detail, color = Paper, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
    }
    HorizontalDivider(color = Line.copy(alpha = .55f))
}
