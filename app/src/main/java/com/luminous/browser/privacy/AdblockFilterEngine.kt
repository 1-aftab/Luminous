package com.luminous.browser.privacy

import android.content.Context
import android.net.Uri
import io.github.edsuns.adblockclient.AdBlockClient
import io.github.edsuns.adblockclient.ResourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/**
 * WebView adapter around the Brave-derived native ad-block engine. The vendored engine compiles
 * ABP/EasyList filter syntax in native code and handles exceptions, options, cosmetics and matching;
 * Luminous owns only list updates, request-type mapping and WebView integration.
 *
 * WebView still has a narrower interception surface than Chromium/Brave: this does not promise
 * Brave parity, and filter-list scriptlets/redirect substitutions are not executed here.
 */
internal class AdblockFilterEngine(context: Context) {
    private val cacheDir = File(context.applicationContext.filesDir, "filter-lists")
    private val snapshot = AtomicReference(FilterSnapshot(null, null))
    private val updateMutex = Mutex()
    @Volatile private var loadedFromDisk = false

    suspend fun initializeAndUpdate() = updateMutex.withLock {
        withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            val easyList = File(cacheDir, "easylist.txt")
            val easyPrivacy = File(cacheDir, "easyprivacy.txt")
            val annoyances = File(cacheDir, "fanboy-annoyance.txt")
            if (!loadedFromDisk) {
                loadCached(easyList, easyPrivacy, annoyances)
                loadedFromDisk = true
            }

            val now = System.currentTimeMillis()
            var updated = false
            if (!easyList.exists() || now - easyList.lastModified() > UPDATE_INTERVAL_MS) {
                updated = downloadIfValid(EASYLIST_URL, easyList) || updated
            }
            if (!easyPrivacy.exists() || now - easyPrivacy.lastModified() > UPDATE_INTERVAL_MS) {
                updated = downloadIfValid(EASYPRIVACY_URL, easyPrivacy) || updated
            }
            if (!annoyances.exists() || now - annoyances.lastModified() > UPDATE_INTERVAL_MS) {
                updated = downloadIfValid(ANNOYANCES_URL, annoyances) || updated
            }
            if (updated) loadCached(easyList, easyPrivacy, annoyances)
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
        val requestUri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
        val requestHost = requestUri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return null
        if (!requestHost.contains('.')) return null
        if (allowlistedHost?.let { requestHost == it || requestHost.endsWith(".$it") } == true) return null

        val source = sourceUrl?.takeIf { runCatching { Uri.parse(it).host }.getOrNull() != null }
            ?: rawUrl
        val type = AdblockResourceTypes.from(isMainFrame, requestUri.path.orEmpty(), accept, destination)
        val current = snapshot.get()
        val adMatch = if (adsEnabled) match(current.ads, rawUrl, source, type) else null
        val trackerMatch = if (trackersEnabled) match(current.trackers, rawUrl, source, type) else null

        // An explicit $important block wins over an exception from another subscription; otherwise
        // exceptions are honored across both lists, as users expect from a combined filter set.
        val important = listOfNotNull(adMatch, trackerMatch).firstOrNull {
            it.shouldBlock && it.matchedRule?.substringAfterLast('$')
                ?.split(',')?.any { option -> option.substringBefore('=').equals("important", true) } == true
        }
        if (important != null) return if (important === adMatch) BlockCategory.AD else BlockCategory.TRACKER
        if (adMatch?.matchedExceptionRule != null || trackerMatch?.matchedExceptionRule != null) return null
        if (adMatch?.shouldBlock == true) return BlockCategory.AD
        if (trackerMatch?.shouldBlock == true) return BlockCategory.TRACKER

        // Small offline emergency fallback when no usable list has been cached.
        if (adsEnabled && BUILTIN_AD_HOSTS.any { requestHost == it || requestHost.endsWith(".$it") }) {
            return BlockCategory.AD
        }
        if (trackersEnabled && BUILTIN_TRACKER_HOSTS.any { requestHost == it || requestHost.endsWith(".$it") }) {
            return BlockCategory.TRACKER
        }
        return null
    }

    fun cosmeticCssFor(rawHost: String): String {
        val host = rawHost.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isBlank()) return ""
        val client = snapshot.get().ads ?: return ""
        return runCatching {
            synchronized(client) { client.getElementHidingSelectors("https://$host/").orEmpty() }
        }.getOrDefault("")
    }

    private fun match(client: AdBlockClient?, url: String, documentUrl: String, type: ResourceType) =
        client?.let { runCatching { synchronized(it) { it.matches(url, documentUrl, type) } }.getOrNull() }

    /** Load a fresh native client and atomically publish both subscriptions together. */
    private fun loadCached(ad: File, privacy: File, annoyances: File) {
        val easyListBytes = readList(ad)
        val privacyBytes = readList(privacy)
        val annoyanceBytes = readList(annoyances)
        if (easyListBytes == null && privacyBytes == null && annoyanceBytes == null) return
        val previous = snapshot.get()
        val adBytes = listOfNotNull(easyListBytes, annoyanceBytes)
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n") { it.toString(Charsets.UTF_8).removePrefix("\uFEFF") }
            ?.toByteArray(Charsets.UTF_8)
        snapshot.set(
            FilterSnapshot(
                ads = adBytes?.let { compile("easylist-and-annoyances", it, cosmetics = true) } ?: previous.ads,
                trackers = privacyBytes?.let { compile("easyprivacy", it, cosmetics = false) } ?: previous.trackers
            )
        )
    }

    private fun readList(file: File): ByteArray? =
        file.takeIf { it.isFile && it.length() in 1..MAX_LIST_BYTES }?.readBytes()

    private fun compile(id: String, bytes: ByteArray, cosmetics: Boolean): AdBlockClient? = runCatching {
        AdBlockClient(id).apply {
            isGenericElementHidingEnabled = cosmetics
            loadBasicData(bytes, true)
            if (getFiltersCount() == 0) error("Filter list compiled with no rules")
        }
    }.getOrNull()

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
            require(connection.url.protocol.equals("https", true) &&
                connection.url.host.lowercase(Locale.ROOT) in ALLOWED_LIST_HOSTS) {
                "Refusing an unexpected filter-list redirect"
            }
            val bytes = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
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
            val normalizedBytes = if (text.length == bytes.size && !text.startsWith('\uFEFF')) bytes else text.toByteArray(Charsets.UTF_8)
            val header = text.lineSequence().take(20).joinToString(" ")
            require(header.contains("Title:", true) && (text.contains("||") || text.contains("##"))) {
                "Downloaded response is not an expected filter list"
            }
            val temp = File(destination.parentFile, destination.name + ".tmp")
            temp.writeBytes(normalizedBytes)
            if (!temp.renameTo(destination)) {
                destination.delete()
                require(temp.renameTo(destination)) { "Could not install filter list" }
            }
            true
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)

    private data class FilterSnapshot(val ads: AdBlockClient?, val trackers: AdBlockClient?)

    companion object {
        private const val EASYLIST_URL = "https://easylist.to/easylist/easylist.txt"
        private const val EASYPRIVACY_URL = "https://easylist.to/easylist/easyprivacy.txt"
        private const val ANNOYANCES_URL = "https://easylist.to/easylist/fanboy-annoyance.txt"
        private const val MAX_LIST_BYTES = 16 * 1024 * 1024
        private const val UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 20_000
        private val ALLOWED_LIST_HOSTS = setOf("easylist.to", "easylist-downloads.adblockplus.org")

        private val BUILTIN_AD_HOSTS = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
            "adnxs.com", "adform.net", "adsrvr.org", "taboola.com", "outbrain.com", "criteo.com",
            "amazon-adsystem.com", "pubmatic.com", "rubiconproject.com", "openx.net", "adcolony.com"
        )
        private val BUILTIN_TRACKER_HOSTS = setOf(
            "google-analytics.com", "googletagmanager.com", "connect.facebook.net", "facebook.net",
            "hotjar.com", "mixpanel.com", "segment.io", "amplitude.com", "scorecardresearch.com",
            "quantserve.com", "clarity.ms", "bat.bing.com", "newrelic.com", "nr-data.net"
        )
    }
}

/** Isolated classification keeps WebView-specific heuristics testable without loading JNI. */
internal object AdblockResourceTypes {
    fun from(isMainFrame: Boolean, path: String, accept: String?, destination: String?): ResourceType {
        if (isMainFrame) return ResourceType.DOCUMENT
        if (destination.equals("document", true) || destination.equals("iframe", true) || destination.equals("frame", true)) {
            return ResourceType.SUBDOCUMENT
        }
        if (destination.equals("script", true)) return ResourceType.SCRIPT
        if (destination.equals("style", true)) return ResourceType.CSS
        if (destination.equals("image", true)) return ResourceType.IMAGE
        if (destination.equals("object", true) || destination.equals("embed", true)) return ResourceType.OBJECT
        if (destination.equals("font", true)) return ResourceType.FONT
        if (destination.equals("video", true) || destination.equals("audio", true)) return ResourceType.MEDIA
        if (destination.equals("empty", true)) return ResourceType.XMLHTTPREQUEST
        if (accept?.contains("text/html", true) == true) return ResourceType.SUBDOCUMENT
        if (accept?.contains("javascript", true) == true) return ResourceType.SCRIPT
        if (accept?.contains("text/css", true) == true) return ResourceType.CSS
        if (accept?.contains("image/", true) == true) return ResourceType.IMAGE
        if (accept?.contains("font/", true) == true) return ResourceType.FONT
        if (accept?.contains("audio/", true) == true || accept?.contains("video/", true) == true) return ResourceType.MEDIA
        val normalizedPath = path.lowercase(Locale.ROOT)
        return when {
            normalizedPath.endsWith(".js") -> ResourceType.SCRIPT
            normalizedPath.endsWith(".css") -> ResourceType.CSS
            normalizedPath.endsWith(".woff") || normalizedPath.endsWith(".woff2") || normalizedPath.endsWith(".ttf") -> ResourceType.FONT
            normalizedPath.endsWith(".png") || normalizedPath.endsWith(".jpg") || normalizedPath.endsWith(".jpeg") || normalizedPath.endsWith(".webp") || normalizedPath.endsWith(".gif") || normalizedPath.endsWith(".svg") -> ResourceType.IMAGE
            normalizedPath.endsWith(".mp4") || normalizedPath.endsWith(".webm") || normalizedPath.endsWith(".mp3") -> ResourceType.MEDIA
            else -> ResourceType.OTHER
        }
    }
}

internal enum class BlockCategory { AD, TRACKER }
