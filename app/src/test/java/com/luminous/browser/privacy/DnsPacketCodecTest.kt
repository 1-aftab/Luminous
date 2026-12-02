package com.luminous.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsPacketCodecTest {
    @Test
    fun parsesOnlyIpv4UdpDnsQueries() {
        val packet = ipv4Udp(queryDns())
        val parsed = DnsPacketCodec.parseIpv4UdpQuery(packet, packet.size)
            ?: error("Expected a valid DNS query packet")
        assertEquals(53000, parsed.sourcePort)
        assertEquals(53, parsed.destinationPort)
        assertEquals("10.111.0.2", parsed.destination.joinToString(".") { (it.toInt() and 0xff).toString() })
        assertEquals(0x1234, ((parsed.dnsMessage[0].toInt() and 0xff) shl 8) or (parsed.dnsMessage[1].toInt() and 0xff))
    }

    @Test
    fun rejectsNonDnsAndTruncatedPackets() {
        val packet = ipv4Udp(queryDns())
        packet[23] = 54 // destination port 54
        assertEquals(null, DnsPacketCodec.parseIpv4UdpQuery(packet, packet.size))
        assertEquals(null, DnsPacketCodec.parseIpv4UdpQuery(packet, 10))
    }

    @Test
    fun buildsReversedIpv4UdpPacketWithDnsResponse() {
        val request = DnsPacketCodec.parseIpv4UdpQuery(ipv4Udp(queryDns()), ipv4Udp(queryDns()).size)!!
        val dnsResponse = queryDns().copyOf().apply { this[2] = 0x81.toByte(); this[3] = 0x80.toByte() }
        val response = DnsPacketCodec.buildIpv4UdpResponse(request, dnsResponse)
        assertEquals(4, (response[0].toInt() and 0xff) ushr 4)
        assertEquals(17, response[9].toInt() and 0xff)
        assertEquals(53, ((response[20].toInt() and 0xff) shl 8) or (response[21].toInt() and 0xff))
        assertEquals(53000, ((response[22].toInt() and 0xff) shl 8) or (response[23].toInt() and 0xff))
        assertTrue(response.copyOfRange(28, response.size).contentEquals(dnsResponse))
    }

    @Test
    fun buildsServfailWithoutAnswerDataAndKeepsQuestion() {
        val query = queryDns()
        val response = DnsPacketCodec.servfail(query)
        assertEquals(query.size, response.size)
        assertEquals(2, response[3].toInt() and 0x0f)
        assertFalse((response[2].toInt() and 0x80) == 0)
        assertEquals(0, (response[6].toInt() or response[7].toInt()))
    }

    private fun queryDns(): ByteArray = byteArrayOf(
        0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00,
        0x01, 'a'.code.toByte(), 0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(), 0x00,
        0x00, 0x01, 0x00, 0x01
    )

    private fun ipv4Udp(dns: ByteArray): ByteArray {
        val result = ByteArray(28 + dns.size)
        result[0] = 0x45
        result[2] = (result.size ushr 8).toByte()
        result[3] = result.size.toByte()
        result[9] = 17
        byteArrayOf(10, 111, 0, 1).copyInto(result, 12)
        byteArrayOf(10, 111, 0, 2).copyInto(result, 16)
        result[20] = 0xcf.toByte()
        result[21] = 0x08
        result[22] = 0x00
        result[23] = 0x35
        val udpLength = dns.size + 8
        result[24] = (udpLength ushr 8).toByte()
        result[25] = udpLength.toByte()
        dns.copyInto(result, 28)
        return result
    }
}
