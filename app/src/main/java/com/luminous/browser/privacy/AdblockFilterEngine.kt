package com.luminous.browser.privacy

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import java.util.regex.Pattern

/**
 * An on-device Adblock Plus-compatible filter-list reader for WebView request interception.
 *
 * It supports the common network-filter syntax, exceptions, resource/party/domain options and
 * cosmetic CSS selectors. It intentionally ignores scriptlets and transformations WebView cannot
 * safely implement. Filter lists are downloaded only from the two fixed HTTPS subscriptions below,
 * size-checked, cached locally, and compiled off the UI thread.
 */
internal class AdblockFilterEngine(context: Context) {
    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.filesDir, "filter-lists")
    private val snapshot = AtomicReference(FilterSnapshot.empty())
    private val updateMutex = Mutex()
    private var loadedFromDisk = false

    suspend fun initializeAndUpdate() = updateMutex.withLock {
        withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            val easyList = File(cacheDir, "easylist.txt")
            val easyPrivacy = File(cacheDir, "easyprivacy.txt")
            if (!loadedFromDisk) {
                loadCached(easyList, easyPrivacy)
                loadedFromDisk = true
            }

            val stale = listOf(easyList, easyPrivacy).any {
                !it.exists() || System.currentTimeMillis() - it.lastModified() > UPDATE_INTERVAL_MS
            }
            if (stale) {
                val changed = downloadIfValid(EASYLIST_URL, easyList) or
                    downloadIfValid(EASYPRIVACY_URL, easyPrivacy)
                if (changed) loadCached(easyList, easyPrivacy)
            }
        }
    }

    fun shouldBlock(
        rawUrl: String,
        sourceUrl: String?,
        isMainFrame: Boolean,
        adsEnabled: Boolean,
        trackersEnabled: Boolean,
        accept: String? = null,
        destination: String? = null,
        allowlistedHost: String? = null
    ): BlockCategory? {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return null
        if (!host.contains('.')) return null
        if (allowlistedHost?.let { host == it || host.endsWith(".$it") } == true) return null

        val sourceHost = sourceUrl?.let { referrer ->
            runCatching { Uri.parse(referrer).host?.lowercase(Locale.ROOT)?.trimEnd('.') }.getOrNull()
        }
        val type = requestType(uri, isMainFrame, accept, destination)
        val current = snapshot.get()
        val adCandidates = if (adsEnabled) current.adRules.candidates(rawUrl).toList() else emptyList()
        val trackerCandidates = if (trackersEnabled) current.trackerRules.candidates(rawUrl).toList() else emptyList()
        val active = adCandidates + trackerCandidates
        val importantMatch = active.any { !it.exception && it.important && it.matches(rawUrl, host, sourceHost, type) }
        // Whitelists override ordinary blocks; an ABP $important rule intentionally overrides them.
        if (!importantMatch && active.any { it.exception && it.matches(rawUrl, host, sourceHost, type) }) return null
        if (adsEnabled && current.adRules.matches(rawUrl, host, sourceHost, type)) return BlockCategory.AD
        if (trackersEnabled && current.trackerRules.matches(rawUrl, host, sourceHost, type)) return BlockCategory.TRACKER

        // Safe offline starter coverage is retained until a list has been downloaded.
        if (adsEnabled && BUILTIN_AD_HOSTS.any { host == it || host.endsWith(".$it") }) return BlockCategory.AD
        if (trackersEnabled && BUILTIN_TRACKER_HOSTS.any { host == it || host.endsWith(".$it") }) return BlockCategory.TRACKER
        return null
    }

    fun cosmeticCssFor(rawHost: String): String {
        val host = rawHost.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isBlank()) return ""
        val rules = snapshot.get().cosmeticRules
        val domainExceptions = HashSet<String>().apply {
            matchingDomains(host).forEach { addAll(rules.exceptionsByDomain[it].orEmpty()) }
        }
        val selectors = LinkedHashSet<String>()
        rules.genericSelectors.forEach {
            if (it !in rules.genericExceptions && it !in domainExceptions) selectors += it
        }
        matchingDomains(host).forEach { domain ->
            rules.selectorsByDomain[domain].orEmpty().forEach { if (it !in domainExceptions) selectors += it }
        }
        return selectors.asSequence().take(MAX_COSMETIC_SELECTORS)
            .joinToString(",\n") { "$it{display:none!important;visibility:hidden!important}" }
    }

    private fun loadCached(ad: File, privacy: File) {
        val adText = ad.takeIf { it.isFile && it.length() <= MAX_LIST_BYTES }?.readText(Charsets.UTF_8).orEmpty()
        val privacyText = privacy.takeIf { it.isFile && it.length() <= MAX_LIST_BYTES }?.readText(Charsets.UTF_8).orEmpty()
        if (adText.isNotBlank() || privacyText.isNotBlank()) {
            snapshot.set(FilterSnapshot(
                adRules = FilterSet.parse(adText),
                trackerRules = FilterSet.parse(privacyText),
                cosmeticRules = CosmeticSet.parse(adText)
            ))
        }
    }

    private fun downloadIfValid(source: String, destination: File): Boolean = runCatching {
        val connection = (URL(source).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LuminousBrowser/1.0 (filter-list updater)")
            setRequestProperty("Accept", "text/plain")
        }
        try {
            require(connection.responseCode in 200..299) { "Filter list HTTP ${connection.responseCode}" }
            require(connection.url.protocol.equals("https", ignoreCase = true) && connection.url.host.equals(URL(source).host, ignoreCase = true)) {
                "Refusing an unexpected filter-list redirect"
            }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_LIST_BYTES) { "Filter list exceeds size limit" }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            val header = text.lineSequence().take(20).joinToString(" ")
            require(header.contains("Title:", ignoreCase = true) && (text.contains("||") || text.contains("##"))) {
                "Downloaded response is not an expected filter list"
            }
            val temp = File(destination.parentFile, destination.name + ".tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(destination)) {
                destination.delete()
                require(temp.renameTo(destination)) { "Could not install filter list" }
            }
            true
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)

    private fun matchingDomains(host: String): Sequence<String> = sequence {
        var current = host
        while (current.contains('.')) {
            yield(current)
            current = current.substringAfter('.')
        }
        yield(current)
    }

    companion object {
        private const val EASYLIST_URL = "https://easylist.to/easylist/easylist.txt"
        private const val EASYPRIVACY_URL = "https://easylist.to/easylist/easyprivacy.txt"
        private const val MAX_LIST_BYTES = 12 * 1024 * 1024
        private const val MAX_COSMETIC_SELECTORS = 450
        private const val UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 15_000

        private val BUILTIN_AD_HOSTS = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
            "adnxs.com", "adform.net", "adsrvr.org", "taboola.com", "outbrain.com", "criteo.com",
            "amazon-adsystem.com", "pubmatic.com", "rubiconproject.com", "openx.net", "adcolony.com",
            "adnxs-simple.com", "advertising.com", "adroll.com", "bidswitch.net", "casalemedia.com",
            "contextweb.com", "demdex.net", "exelator.com", "flashtalking.com", "lijit.com",
            "media.net", "moatads.com", "omtrdc.net", "smartadserver.com", "spotxchange.com",
            "undertone.com", "yieldmo.com", "33across.com", "adsafeprotected.com", "appnexus.com"
        )
        private val BUILTIN_TRACKER_HOSTS = setOf(
            "google-analytics.com", "googletagmanager.com", "connect.facebook.net", "facebook.net",
            "hotjar.com", "mixpanel.com", "segment.io", "amplitude.com", "scorecardresearch.com",
            "quantserve.com", "clarity.ms", "bat.bing.com", "newrelic.com", "nr-data.net",
            "branch.io", "fullstory.com", "heap.io", "intercom.io", "mouseflow.com", "optimizely.com",
            "pendo.io", "sentry.io", "tealiumiq.com", "crazyegg.com", "clicktale.net"
        )
    }
}

internal enum class BlockCategory { AD, TRACKER }

private data class FilterSnapshot(
    val adRules: FilterSet,
    val trackerRules: FilterSet,
    val cosmeticRules: CosmeticSet
) {
    companion object {
        fun empty() = FilterSnapshot(FilterSet.empty(), FilterSet.empty(), CosmeticSet.empty())
    }
}

private data class FilterSet(
    val byToken: Map<String, List<NetworkRule>>,
    val fallback: List<NetworkRule>
) {
    fun candidates(url: String): Sequence<NetworkRule> {
        val tokens = tokenize(url)
        return sequence {
            yieldAll(fallback)
            tokens.forEach { yieldAll(byToken[it].orEmpty()) }
        }
    }

    fun matches(url: String, host: String, sourceHost: String?, type: RequestType?): Boolean =
        candidates(url).any { !it.exception && it.matches(url, host, sourceHost, type) }

    companion object {
        fun empty() = FilterSet(emptyMap(), emptyList())

        fun parse(text: String): FilterSet {
            val index = HashMap<String, MutableList<NetworkRule>>()
            val fallback = ArrayList<NetworkRule>()
            text.lineSequence().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("!") || line.startsWith("[") || line.contains("##") || line.contains("#@#") || line.contains("#?#")) return@forEach
                val rule = NetworkRule.parse(line) ?: return@forEach
                val token = rule.indexToken
                if (token == null) fallback += rule else index.getOrPut(token) { ArrayList() }.add(rule)
            }
            return FilterSet(index.mapValues { it.value.toList() }, fallback.toList())
        }
    }
}

internal data class NetworkRule(
    val regex: Pattern,
    val exception: Boolean,
    val includeTypes: Set<RequestType>,
    val excludeTypes: Set<RequestType>,
    val thirdParty: Boolean?,
    val important: Boolean,
    val includeDomains: List<String>,
    val excludeDomains: List<String>,
    val indexToken: String?
) {
    fun matches(url: String, host: String, sourceHost: String?, type: RequestType?): Boolean {
        if (type == null && (includeTypes.isNotEmpty() || excludeTypes.isNotEmpty())) return false
        if (type != null && includeTypes.isNotEmpty() && type !in includeTypes) return false
        if (type != null && type in excludeTypes) return false
        if (thirdParty != null) {
            val source = sourceHost ?: return false
            val party = !(source == host || source.endsWith(".$host") || host.endsWith(".$source"))
            if (party != thirdParty) return false
        }
        if (includeDomains.isNotEmpty() && (sourceHost == null || includeDomains.none { domainMatches(sourceHost, it) })) return false
        if (sourceHost != null && excludeDomains.any { domainMatches(sourceHost, it) }) return false
        return regex.matcher(url).find()
    }

    companion object {
        private val RESOURCE_TYPES = mapOf(
            "document" to RequestType.DOCUMENT,
            "subdocument" to RequestType.SUBDOCUMENT,
            "script" to RequestType.SCRIPT,
            "image" to RequestType.IMAGE,
            "stylesheet" to RequestType.STYLESHEET,
            "xmlhttprequest" to RequestType.XHR,
            "font" to RequestType.FONT,
            "media" to RequestType.MEDIA,
            "object" to RequestType.OBJECT,
            "ping" to RequestType.OTHER,
            "websocket" to RequestType.OTHER,
            "other" to RequestType.OTHER
        )
        private val SUPPORTED_OPTIONS = RESOURCE_TYPES.keys + setOf(
            "third-party", "3p", "match-case", "important", "domain"
        )
        private val LITERAL = Regex("[a-zA-Z0-9]{4,}")

        fun parse(raw: String): NetworkRule? {
            var line = raw
            if (line.length > 2048) return null
            val exception = line.startsWith("@@")
            if (exception) line = line.substring(2)
            val optionsAt = line.lastIndexOf('$')
            val optionText = if (optionsAt >= 0) line.substring(optionsAt + 1) else ""
            val patternText = if (optionsAt >= 0) line.substring(0, optionsAt) else line
            val options = if (optionText.isNotEmpty()) optionText.split(',') else emptyList()
            val includeTypes = LinkedHashSet<RequestType>()
            val excludeTypes = LinkedHashSet<RequestType>()
            var thirdParty: Boolean? = null
            val important = options.any { it.equals("important", true) }
            var includeDomains = emptyList<String>()
            var excludeDomains = emptyList<String>()
            for (rawOption in options) {
                val option = rawOption.trim().lowercase(Locale.ROOT)
                if (option.isEmpty()) return null
                if (option.startsWith("domain=")) {
                    val domains = option.substringAfter('=').split('|').filter(String::isNotBlank)
                    includeDomains = domains.filterNot { it.startsWith('~') }.map { it.trimStart('.').trimStart('~') }
                    excludeDomains = domains.filter { it.startsWith('~') }.map { it.drop(1).trimStart('.') }
                    continue
                }
                val negated = option.startsWith('~')
                val name = option.removePrefix("~")
                if (name !in SUPPORTED_OPTIONS) return null // Do not misapply transforms we cannot implement.
                val resourceType = RESOURCE_TYPES[name]
                if (resourceType != null) {
                    if (negated) excludeTypes += resourceType else includeTypes += resourceType
                } else if (name == "third-party" || name == "3p") {
                    thirdParty = !negated
                }
            }
            if (patternText.isBlank()) return null
            val token = LITERAL.findAll(patternText).maxByOrNull { it.value.length }?.value?.lowercase(Locale.ROOT)
            val flags = if (options.any { it.equals("match-case", true) }) 0 else Pattern.CASE_INSENSITIVE
            val regex = runCatching { Pattern.compile(toRegex(patternText), flags) }.getOrNull() ?: return null
            return NetworkRule(regex, exception, includeTypes, excludeTypes, thirdParty, important, includeDomains, excludeDomains, token)
        }

        private fun toRegex(pattern: String): String {
            val out = StringBuilder()
            var i = 0
            if (pattern.startsWith("||")) {
                out.append("^[a-zA-Z][a-zA-Z0-9+.-]*://(?:[^/?#]*\\.)?")
                i = 2
            } else if (pattern.startsWith('|')) {
                out.append('^')
                i = 1
            }
            while (i < pattern.length) {
                val c = pattern[i]
                when {
                    c == '*' -> out.append(".*")
                    c == '^' -> out.append("(?:[^a-zA-Z0-9_.%-]|$)")
                    c == '|' && i == pattern.lastIndex -> out.append('$')
                    c in ".?+()[]{}\\$" -> out.append('\\').append(c)
                    else -> out.append(c)
                }
                i++
            }
            return out.toString()
        }
    }
}

internal enum class RequestType { DOCUMENT, SUBDOCUMENT, SCRIPT, IMAGE, STYLESHEET, XHR, FONT, MEDIA, OBJECT, OTHER }

private fun requestType(uri: Uri, isMainFrame: Boolean, accept: String?, destination: String?): RequestType? {
    if (isMainFrame) return RequestType.DOCUMENT
    when (destination?.lowercase(Locale.ROOT)) {
        "document" -> return RequestType.DOCUMENT
        "iframe", "frame" -> return RequestType.SUBDOCUMENT
        "script" -> return RequestType.SCRIPT
        "style" -> return RequestType.STYLESHEET
        "image" -> return RequestType.IMAGE
        "font" -> return RequestType.FONT
        "audio", "video", "track" -> return RequestType.MEDIA
        "empty" -> return RequestType.XHR
        "object" -> return RequestType.OBJECT
    }
    val path = uri.path.orEmpty().lowercase(Locale.ROOT)
    return when {
        path.endsWith(".js") || path.endsWith(".mjs") -> RequestType.SCRIPT
        path.endsWith(".css") -> RequestType.STYLESHEET
        path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".svg") || path.endsWith(".ico") -> RequestType.IMAGE
        path.endsWith(".woff") || path.endsWith(".woff2") || path.endsWith(".ttf") || path.endsWith(".otf") -> RequestType.FONT
        path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mp3") || path.endsWith(".m3u8") -> RequestType.MEDIA
        accept?.contains("text/css", true) == true -> RequestType.STYLESHEET
        accept?.contains("image/", true) == true -> RequestType.IMAGE
        accept?.contains("font/", true) == true -> RequestType.FONT
        accept?.contains("application/json", true) == true || accept?.contains("text/xml", true) == true -> RequestType.XHR
        else -> null
    }
}

private fun domainMatches(host: String, domain: String): Boolean = host == domain || host.endsWith(".$domain")

private val URL_TOKEN_PATTERN = Regex("[a-zA-Z0-9]{4,}")

private fun tokenize(value: String): Set<String> = URL_TOKEN_PATTERN
    .findAll(value.lowercase(Locale.ROOT)).map { it.value }.toSet()

private data class CosmeticSet(
    val genericSelectors: List<String>,
    val genericExceptions: List<String>,
    val selectorsByDomain: Map<String, List<String>>,
    val exceptionsByDomain: Map<String, List<String>>
) {
    companion object {
        fun empty() = CosmeticSet(emptyList(), emptyList(), emptyMap(), emptyMap())

        fun parse(text: String): CosmeticSet {
            val generic = LinkedHashSet<String>()
            val genericExceptions = LinkedHashSet<String>()
            val perDomain = HashMap<String, MutableSet<String>>()
            val exceptions = HashMap<String, MutableSet<String>>()
            text.lineSequence().forEach { raw ->
                val line = raw.trim()
                val marker = when {
                    line.contains("#@#") -> "#@#"
                    line.contains("##") -> "##"
                    else -> return@forEach
                }
                if (line.startsWith('!') || line.startsWith('[')) return@forEach
                val index = if (marker == "##" && line.startsWith("###")) 0 else line.indexOf(marker)
                val domainPart = if (marker == "##" && line.startsWith("###")) "" else line.substring(0, index)
                val selector = if (marker == "##" && line.startsWith("###")) line.substring(2).trim() else line.substring(index + marker.length).trim()
                if (selector.isEmpty() || selector.length > 500 || selector.contains('{') || selector.contains('}') || selector.contains(';')) return@forEach
                val domainTokens = domainPart.split(',').map(String::trim).filter(String::isNotBlank)
                if (domainTokens.any { it.startsWith('~') }) return@forEach // mixed include/exclude cosmetic syntax is intentionally skipped
                val excluded = marker == "#@#"
                if (domainTokens.isEmpty()) {
                    if (excluded) genericExceptions += selector else generic += selector
                } else {
                    val target = if (excluded) exceptions else perDomain
                    domainTokens.map { it.lowercase(Locale.ROOT).trimStart('.') }
                        .forEach { target.getOrPut(it) { LinkedHashSet() }.add(selector) }
                }
            }
            return CosmeticSet(
                generic.toList(), genericExceptions.toList(),
                perDomain.mapValues { it.value.toList() },
                exceptions.mapValues { it.value.toList() }
            )
        }
    }
}

