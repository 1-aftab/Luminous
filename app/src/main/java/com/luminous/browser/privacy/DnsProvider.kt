package com.luminous.browser.privacy

/** Providers support Android Private DNS (DoT) and the app-scoped DoH resolver tunnel. */
enum class DnsProvider(
    val id: String,
    val title: String,
    val hostname: String,
    val detail: String,
    val dohHost: String,
    val bootstrapIpv4: String
) {
    CLOUDFLARE("cloudflare", "Cloudflare", "one.one.one.one", "Standard resolver · no content filtering", "cloudflare-dns.com", "1.1.1.1"),
    GOOGLE("google", "Google Public DNS", "dns.google", "Standard resolver", "dns.google", "8.8.8.8"),
    QUAD9("quad9", "Quad9", "dns.quad9.net", "Security filtering for known malicious domains", "dns.quad9.net", "9.9.9.9"),
    MULLVAD("mullvad", "Mullvad DNS", "dns.mullvad.net", "Standard resolver · account not required", "doh.mullvad.net", "194.242.2.2"),
    ADGUARD_FILTERING("adguard", "AdGuard DNS", "dns.adguard-dns.com", "Blocks many ad and tracker domains at DNS level", "dns.adguard-dns.com", "94.140.14.14"),
    ADGUARD_UNFILTERED("adguard-unfiltered", "AdGuard DNS · unfiltered", "unfiltered.adguard-dns.com", "No ad or content filtering", "unfiltered.adguard-dns.com", "94.140.14.140");

    val dohPath: String get() = "/dns-query"

    companion object {
        fun fromId(value: String?): DnsProvider = entries.firstOrNull { it.id == value } ?: CLOUDFLARE
    }
}
