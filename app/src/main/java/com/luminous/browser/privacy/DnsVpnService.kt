package com.luminous.browser.privacy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.luminous.browser.data.BrowserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** DNS-only VPN interface. Only Luminous is allow-listed; non-DNS traffic is not routed here. */
class DnsVpnService : VpnService() {
    @Volatile private var tunnel: ParcelFileDescriptor? = null
    @Volatile private var reader: Thread? = null
    @Volatile private var selectedProvider: DnsProvider = DnsProvider.CLOUDFLARE
    private val writeLock = Any()
    private val workers by lazy {
        ThreadPoolExecutor(
            2, 4, 30, TimeUnit.SECONDS, ArrayBlockingQueue(48),
            { task -> Thread(task, "Luminous-DoH").apply { isDaemon = true } },
            ThreadPoolExecutor.CallerRunsPolicy()
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val providerId = intent?.getStringExtra(EXTRA_PROVIDER)
            ?: getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PREF_PROVIDER, null)
        val provider = DnsProvider.fromId(providerId)
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PREF_PROVIDER, provider.id).apply()
        val needsRestart = tunnel == null || selectedProvider != provider
        selectedProvider = provider
        startForeground(NOTIFICATION_ID, buildNotification())
        if (needsRestart) {
            stopTunnel()
            startTunnel(provider)
        }
        return START_STICKY
    }

    private fun startTunnel(provider: DnsProvider) {
        val established = runCatching {
            Builder()
                .setSession("Luminous DNS · ${provider.title}")
                .setMtu(1400)
                .setBlocking(true)
                .addAddress(TUNNEL_ADDRESS, 32)
                .addDnsServer(DNS_ADDRESS)
                .addRoute(DNS_ADDRESS, 32)
                .addAllowedApplication(packageName)
                .establish()
        }.getOrNull()
        if (established == null) {
            persistEnabled(false)
            stopSelf()
            return
        }
        tunnel = established
        reader = Thread({ readPackets(established, provider) }, "Luminous-DNS-tun").apply {
            isDaemon = true
            start()
        }
    }

    private fun readPackets(descriptor: ParcelFileDescriptor, provider: DnsProvider) {
        val input = runCatching { FileInputStream(descriptor.fileDescriptor) }.getOrNull() ?: return
        val output = runCatching { FileOutputStream(descriptor.fileDescriptor) }.getOrNull() ?: return
        val packetBuffer = ByteArray(32 * 1024)
        try {
            while (!Thread.currentThread().isInterrupted && tunnel === descriptor) {
                val count = input.read(packetBuffer)
                if (count <= 0) continue
                val query = DnsPacketCodec.parseIpv4UdpQuery(packetBuffer, count) ?: continue
                if (!query.destination.contentEquals(DNS_ADDRESS_BYTES)) continue
                workers.execute {
                    val response = runCatching { DnsOverHttps.exchange(provider, query.dnsMessage, this) }
                        .getOrElse { DnsPacketCodec.servfail(query.dnsMessage) }
                    val safeResponse = if (response.size <= MAX_TUN_DNS_MESSAGE) response
                        else DnsPacketCodec.servfail(query.dnsMessage)
                    val packet = DnsPacketCodec.buildIpv4UdpResponse(query, safeResponse)
                    synchronized(writeLock) {
                        if (tunnel === descriptor) runCatching { output.write(packet); output.flush() }
                    }
                }
            }
        } catch (_: IOException) {
            // Closing the descriptor is the normal stop/reconfigure path.
        } finally {
            runCatching { input.close() }
            runCatching { output.close() }
        }
    }

    private fun stopTunnel() {
        val old = tunnel
        tunnel = null
        reader?.interrupt()
        reader = null
        runCatching { old?.close() }
    }

    override fun onRevoke() {
        stopTunnel()
        persistEnabled(false)
        stopSelf()
        super.onRevoke()
    }

    private fun persistEnabled(enabled: Boolean) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            BrowserPreferences(applicationContext).setDnsVpnEnabled(enabled)
        }
    }

    override fun onDestroy() {
        stopTunnel()
        workers.shutdownNow()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Luminous DNS", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder.setSmallIcon(com.luminous.browser.R.drawable.ic_luminous_monochrome)
            .setContentTitle("Luminous DNS is active")
            .setContentText("${selectedProvider.title} · DNS for Luminous only")
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_START = "com.luminous.browser.action.START_DNS_VPN"
        const val ACTION_STOP = "com.luminous.browser.action.STOP_DNS_VPN"
        const val EXTRA_PROVIDER = "dns_provider"
        private const val CHANNEL_ID = "luminous_dns_vpn"
        private const val NOTIFICATION_ID = 771
        private const val MAX_TUN_DNS_MESSAGE = 1372 // 1400-byte MTU minus IPv4 and UDP headers.
        private const val PREFS = "luminous_dns_vpn"
        private const val PREF_PROVIDER = "provider_id"
        private const val TUNNEL_ADDRESS = "10.111.0.1"
        private const val DNS_ADDRESS = "10.111.0.2"
        private val DNS_ADDRESS_BYTES = byteArrayOf(10, 111, 0, 2)
    }
}

/** Validated IPv4/UDP DNS framing. No raw DNS payload or private browsing URL is persisted. */
internal object DnsPacketCodec {
    internal data class Query(
        val source: ByteArray,
        val destination: ByteArray,
        val sourcePort: Int,
        val destinationPort: Int,
        val dnsMessage: ByteArray
    )

    fun parseIpv4UdpQuery(packet: ByteArray, size: Int): Query? {
        if (size < 28 || ((packet[0].toInt() and 0xff) ushr 4) != 4) return null
        val ipHeaderLength = (packet[0].toInt() and 0x0f) * 4
        if (ipHeaderLength < 20 || size < ipHeaderLength + 8 || (packet[9].toInt() and 0xff) != 17) return null
        val totalLength = unsignedShort(packet, 2)
        if (totalLength < ipHeaderLength + 8 || totalLength > size) return null
        val fragment = unsignedShort(packet, 6)
        if ((fragment and 0x3fff) != 0) return null
        val sourcePort = unsignedShort(packet, ipHeaderLength)
        val destinationPort = unsignedShort(packet, ipHeaderLength + 2)
        if (destinationPort != 53) return null
        val udpLength = unsignedShort(packet, ipHeaderLength + 4)
        if (udpLength < 20 || ipHeaderLength + udpLength > totalLength) return null
        val dnsLength = udpLength - 8
        if (dnsLength !in 12..65_507) return null
        val message = packet.copyOfRange(ipHeaderLength + 8, ipHeaderLength + 8 + dnsLength)
        val flags = unsignedShort(message, 2)
        if ((flags and 0x8000) != 0) return null // DNS responses are not forwarded as queries.
        return Query(
            packet.copyOfRange(12, 16), packet.copyOfRange(16, 20), sourcePort, destinationPort, message
        )
    }

    fun buildIpv4UdpResponse(query: Query, dnsResponse: ByteArray): ByteArray {
        require(dnsResponse.size in 12..65_507)
        val udpLength = dnsResponse.size + 8
        val packet = ByteArray(20 + udpLength)
        packet[0] = 0x45
        putShort(packet, 2, packet.size)
        packet[8] = 64
        packet[9] = 17
        query.destination.copyInto(packet, 12)
        query.source.copyInto(packet, 16)
        putShort(packet, 20, query.destinationPort)
        putShort(packet, 22, query.sourcePort)
        putShort(packet, 24, udpLength)
        dnsResponse.copyInto(packet, 28)
        putShort(packet, 10, checksum(packet, 0, 20))
        // A zero UDP checksum is valid for IPv4.
        return packet
    }

    fun servfail(query: ByteArray): ByteArray {
        if (query.size < 12) return byteArrayOf()
        val questionEnd = questionSectionEnd(query) ?: return query.copyOf(12).apply {
            val flags = unsignedShort(this, 2)
            putShort(this, 2, (flags and 0x7900) or 0x8082)
            putShort(this, 4, 0)
            putShort(this, 6, 0)
            putShort(this, 8, 0)
            putShort(this, 10, 0)
        }
        val response = query.copyOf(questionEnd)
        val flags = unsignedShort(response, 2)
        putShort(response, 2, (flags and 0x7900) or 0x8082)
        putShort(response, 4, unsignedShort(query, 4))
        putShort(response, 6, 0)
        putShort(response, 8, 0)
        putShort(response, 10, 0)
        return response
    }

    private fun questionSectionEnd(message: ByteArray): Int? {
        val questionCount = unsignedShort(message, 4)
        var offset = 12
        repeat(questionCount) {
            var jumps = 0
            while (offset < message.size) {
                val labelLength = message[offset].toInt() and 0xff
                offset++
                if (labelLength == 0) break
                if ((labelLength and 0xc0) == 0xc0) {
                    if (offset >= message.size) return null
                    offset++
                    break
                }
                if (labelLength > 63 || offset + labelLength > message.size) return null
                offset += labelLength
                if (++jumps > 128) return null
            }
            if (offset + 4 > message.size) return null
            offset += 4
        }
        return offset.takeIf { it <= message.size }
    }

    private fun checksum(bytes: ByteArray, start: Int, length: Int): Int {
        var sum = 0L
        var i = start
        while (i < start + length) {
            sum += ((bytes[i].toInt() and 0xff) shl 8) or (bytes[i + 1].toInt() and 0xff)
            i += 2
        }
        while (sum ushr 16 != 0L) sum = (sum and 0xffff) + (sum ushr 16)
        return sum.inv().toInt() and 0xffff
    }

    private fun unsignedShort(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xff) shl 8) or (bytes[offset + 1].toInt() and 0xff)

    private fun putShort(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value ushr 8).toByte()
        bytes[offset + 1] = value.toByte()
    }
}

/** DNS-over-HTTPS using a pinned bootstrap IP plus normal TLS SNI and hostname validation. */
private object DnsOverHttps {
    fun exchange(provider: DnsProvider, query: ByteArray, vpn: VpnService): ByteArray {
        require(query.size in 12..65_000)
        val raw = Socket()
        try {
            check(vpn.protect(raw)) { "Could not protect the DoH socket from the VPN route" }
            raw.connect(InetSocketAddress(provider.bootstrapIpv4, 443), TIMEOUT_MS)
            raw.soTimeout = TIMEOUT_MS
            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(raw, provider.dohHost, 443, true) as SSLSocket
            try {
                ssl.soTimeout = TIMEOUT_MS
                ssl.sslParameters = ssl.sslParameters.apply {
                    serverNames = listOf(SNIHostName(provider.dohHost))
                }
                ssl.startHandshake()
                check(HttpsURLConnection.getDefaultHostnameVerifier().verify(provider.dohHost, ssl.session)) {
                    "DoH TLS hostname check failed"
                }

                val output = BufferedOutputStream(ssl.outputStream)
                val requestHeaders = "POST ${provider.dohPath} HTTP/1.1\r\n" +
                    "Host: ${provider.dohHost}\r\n" +
                    "Accept: application/dns-message\r\n" +
                    "Content-Type: application/dns-message\r\n" +
                    "Content-Length: ${query.size}\r\n" +
                    "Connection: close\r\n\r\n"
                output.write(requestHeaders.toByteArray(StandardCharsets.US_ASCII))
                output.write(query)
                output.flush()

                val input = BufferedInputStream(ssl.inputStream)
                val status = readAsciiLine(input, 512)
                val statusCode = status.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
                check(status.startsWith("HTTP/1.") && statusCode in 200..299) {
                    "DoH provider returned an unsuccessful status"
                }
                val headers = HashMap<String, String>()
                var headerBytes = 0
                while (true) {
                    val line = readAsciiLine(input, 4096)
                    headerBytes += line.length
                    check(headerBytes <= 16_384) { "DoH response headers are too large" }
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
                return when {
                    headers["transfer-encoding"]?.contains("chunked", true) == true -> readChunked(input)
                    headers["content-length"] != null -> readFixed(input, headers.getValue("content-length").toInt())
                    else -> readToEnd(input)
                }.also { response ->
                    check(response.size in 12..65_507) { "Invalid DNS response length" }
                    check(response[0] == query[0] && response[1] == query[1] &&
                        ((response[2].toInt() and 0xff) and 0x80) != 0) { "DoH reply is not a response to this query" }
                }
            } finally {
                runCatching { ssl.close() }
            }
        } finally {
            runCatching { raw.close() }
        }
    }

    private fun readChunked(input: BufferedInputStream): ByteArray {
        val output = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readAsciiLine(input, 128).substringBefore(';').trim()
            val chunkSize = sizeLine.toIntOrNull(16) ?: error("Invalid HTTP chunk length")
            if (chunkSize == 0) {
                while (readAsciiLine(input, 4096).isNotEmpty()) Unit
                break
            }
            require(chunkSize > 0 && output.size() + chunkSize <= 65_507)
            readExactly(input, chunkSize).also(output::write)
            check(readAsciiLine(input, 4).isEmpty()) { "Malformed HTTP chunk" }
        }
        return output.toByteArray()
    }

    private fun readFixed(input: BufferedInputStream, size: Int): ByteArray {
        require(size in 12..65_507)
        return readExactly(input, size)
    }

    private fun readToEnd(input: BufferedInputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= 65_507)
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun readExactly(input: BufferedInputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count < 0) throw IOException("Truncated DoH HTTP response")
            offset += count
        }
        return bytes
    }

    private fun readAsciiLine(input: BufferedInputStream, maxLength: Int): String {
        val output = ByteArrayOutputStream()
        var previous = -1
        while (output.size() <= maxLength) {
            val current = input.read()
            if (current < 0) break
            if (previous == '\r'.code && current == '\n'.code) {
                val bytes = output.toByteArray()
                return bytes.copyOf(bytes.size - 1).toString(StandardCharsets.US_ASCII)
            }
            output.write(current)
            previous = current
        }
        throw IOException("Invalid or oversized HTTP header line")
    }

    private const val TIMEOUT_MS = 5_000
}
