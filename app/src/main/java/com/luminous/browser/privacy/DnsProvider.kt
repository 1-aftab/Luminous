package com.luminous.browser.privacy

/** Public DNS-over-TLS endpoints compatible with Android's Private DNS setting. */
enum class DnsProvider(
    val id: String,
    val title: String,
    val hostname: String,
    val detail: String
) {
    CLOUDFLARE("cloudflare", "Cloudflare", "one.one.one.one", "Standard resolver · no content filtering"),
    GOOGLE("google", "Google Public DNS", "dns.google", "Standard resolver"),
    QUAD9("quad9", "Quad9", "dns.quad9.net", "Security filtering for known malicious domains"),
    MULLVAD("mullvad", "Mullvad DNS", "dns.mullvad.net", "Standard resolver · Mullvad account not required"),
    ADGUARD_UNFILTERED("adguard-unfiltered", "AdGuard DNS · unfiltered", "unfiltered.adguard-dns.com", "No ad or content filtering");

    companion object {
        fun fromId(value: String?): DnsProvider = entries.firstOrNull { it.id == value } ?: CLOUDFLARE
    }
}
