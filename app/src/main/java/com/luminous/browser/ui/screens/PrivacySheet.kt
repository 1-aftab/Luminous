package com.luminous.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luminous.browser.ui.components.LuminousCard
import com.luminous.browser.ui.components.SectionHeader
import com.luminous.browser.ui.components.StatTile
import com.luminous.browser.ui.components.SwitchRow
import com.luminous.browser.ui.components.TonalButton
import com.luminous.browser.ui.components.Tone
import com.luminous.browser.ui.theme.Dimens
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousFonts
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Shield
import com.luminous.browser.ui.theme.Spacing

/**
 * Privacy dashboard: the session's block counts, the two local filters, the secure-connection
 * note and the browsing-data action. Numbers come straight from the blocker; nothing is derived.
 */
@Composable
internal fun PrivacyContent(
    adsBlocked: Int,
    trackersBlocked: Int,
    adBlocking: Boolean,
    trackerBlocking: Boolean,
    secure: Boolean,
    onAdBlocking: (Boolean) -> Unit,
    onTrackerBlocking: (Boolean) -> Unit,
    onClearData: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        LuminousCard {
            Text("THIS SESSION", color = Muted, style = LuminousFonts.overline)
            Spacer(Modifier.height(Dimens.SPACE_XS.dp))
            Text("Protection runs locally on this device.", color = Paper, style = LuminousFonts.sectionTitle)
            Text(
                "Counts are requests matched by enabled network filters; cosmetic rules do not count here.",
                color = Muted,
                style = LuminousFonts.rowDetail
            )
            Spacer(Modifier.height(Spacing.lg))
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp)
            Row(Modifier.fillMaxWidth()) {
                StatTile("Ads blocked", adsBlocked.toString(), icon = Icons.Default.Block, modifier = Modifier.weight(1f))
                StatTile("Trackers blocked", trackersBlocked.toString(), icon = Icons.Default.Shield, modifier = Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(Spacing.xl))
        SectionHeader("PROTECTION CONTROLS")
        LuminousCard(contentPadding = PaddingValues(0.dp)) {
            SwitchRow(
                title = "Block ads",
                subtitle = "Block requests to known ad domains",
                checked = adBlocking,
                onChange = onAdBlocking
            )
            HorizontalDivider(color = Line, thickness = Dimens.HAIRLINE.dp, modifier = Modifier.padding(start = Spacing.lg))
            SwitchRow(
                title = "Block trackers",
                subtitle = "Block known analytics and tracking hosts",
                checked = trackerBlocking,
                onChange = onTrackerBlocking
            )
        }

        if (secure) {
            Spacer(Modifier.height(Spacing.lg))
            SecureConnectionRow()
        }

        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "EasyList, Fanboy's Annoyance, and EasyPrivacy use a Brave-derived native filter engine, are cached on-device, and refresh over HTTPS when available. " +
                "WebView cannot apply every filter-list feature; some ads or trackers may remain, and some sites may break. Optional Luminous DNS uses a DNS-only VPN and sends domain lookups to the selected resolver; it does not hide your IP or tunnel website traffic.",
            color = Muted,
            style = LuminousFonts.caption
        )
        Spacer(Modifier.height(Spacing.xl))
        TonalButton(
            text = "Clear browsing data",
            icon = Icons.Default.DeleteOutline,
            tone = Tone.Danger,
            onClick = onClearData
        )
    }
}

@Composable
private fun SecureConnectionRow() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.SPACE_XS.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Shield, contentDescription = null, tint = Shield, modifier = Modifier.size(Dimens.ICON_MD.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text("Secure connection · HTTPS", color = Shield, style = LuminousFonts.action)
    }
}
