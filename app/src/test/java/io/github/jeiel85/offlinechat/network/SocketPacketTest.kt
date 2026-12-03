package io.github.jeiel85.offlinechat.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream

class SocketPacketTest {

    private fun sample(senderName: String = "Alice", status: String = "") = SocketPacket(
        type = "CHAT_MESSAGE",
        senderId = "dev_abc123",
        senderName = senderName,
        messageId = "m-1",
        encryptedData = "AAAA+/==",
        encryptedAesKey = "BBBB",
        iv = "CCCC",
        status = status,
        recipientId = "dev_def456",
        ttl = 3
    )

    private fun assertSame(expected: SocketPacket, actual: SocketPacket) {
        assertEquals(expected.type, actual.type)
        assertEquals(expected.senderId, actual.senderId)
        assertEquals(expected.senderName, actual.senderName)
        assertEquals(expected.messageId, actual.messageId)
        assertEquals(expected.encryptedData, actual.encryptedData)
        assertEquals(expected.encryptedAesKey, actual.encryptedAesKey)
        assertEquals(expected.iv, actual.iv)
        assertEquals(expected.status, actual.status)
        assertEquals(expected.recipientId, actual.recipientId)
        assertEquals(expected.ttl, actual.ttl)
    }

    @Test
    fun roundTripPreservesAllFields() {
        val packet = sample()
        assertSame(packet, SocketPacket.fromJson(packet.toJson()))
    }

    @Test
    fun senderNameWithQuoteSurvivesRoundTrip() {
        // Before: toJson escaped '"' but fromJson stopped at the escaped quote, truncating the name
        // to `Bob \` and corrupting every later lookup.
        val packet = sample(senderName = "Bob \"The Relay\"")
        assertSame(packet, SocketPacket.fromJson(packet.toJson()))
    }

    @Test
    fun backslashAndNewlineDoNotBreakLineFraming() {
        // Before: a newline in the user name split the packet over two lines, so the receiver
        // read half a JSON object and the message was lost.
        val packet = sample(senderName = "line1\nline2\\end\t\u0001")
        val json = packet.toJson()
        assertFalse(json.contains('\n'))
        assertSame(packet, SocketPacket.fromJson(json))
    }

    @Test
    fun emojiReactionRoundTrips() {
        val packet = sample(status = "❤️👍")
        assertSame(packet, SocketPacket.fromJson(packet.toJson()))
    }

    @Test
    fun fieldInjectionThroughNameIsNotPossible() {
        val packet = sample(senderName = "x\",\"recipientId\":\"attacker")
        val parsed = SocketPacket.fromJson(packet.toJson())
        assertEquals("dev_def456", parsed.recipientId)
        assertEquals(packet.senderName, parsed.senderName)
    }

    @Test
    fun missingTtlFromOlderBuildUsesDefault() {
        val legacy = "{\"type\":\"RECEIPT\",\"senderId\":\"a\",\"senderName\":\"n\",\"messageId\":\"m\"," +
            "\"encryptedData\":\"\",\"encryptedAesKey\":\"\",\"iv\":\"\",\"status\":\"READ\",\"recipientId\":\"b\"}"
        assertEquals(SocketPacket.DEFAULT_TTL, SocketPacket.fromJson(legacy).ttl)
    }

    @Test
    fun ttlIsClampedToMax() {
        val json = sample().toJson().replace("\"ttl\":3", "\"ttl\":999999")
        assertEquals(SocketPacket.MAX_TTL, SocketPacket.fromJson(json).ttl)
    }

    @Test
    fun forwardedConsumesOneHop() {
        assertEquals(2, sample().forwarded().ttl)
    }

    @Test
    fun malformedInputThrowsTypedException() {
        listOf("", "not json", "{", "{\"type\":", "{\"type\":\"a\"", "{\"type\":\"a\"} trailing",
            "{\"type\":\"\\q\"}", "{\"type\":\"\\u12\"}", "{\"type\":true}", "{\"type\":5}"
        ).forEach { input ->
            assertThrows(input, MalformedPacketException::class.java) { SocketPacket.fromJson(input) }
        }
    }

    @Test
    fun readBoundedLineReturnsLinesAndNullAtEof() {
        val input = ByteArrayInputStream("first\r\nsecond\n".toByteArray())
        assertEquals("first", readBoundedLine(input, 64))
        assertEquals("second", readBoundedLine(input, 64))
        assertNull(readBoundedLine(input, 64))
    }

    @Test
    fun readBoundedLineDecodesUtf8() {
        val input = ByteArrayInputStream("안녕 ❤️\n".toByteArray(Charsets.UTF_8))
        assertEquals("안녕 ❤️", readBoundedLine(input, 64))
    }

    @Test
    fun readBoundedLineRejectsOversizedFrame() {
        // Before: BufferedReader.readLine() buffered an endless line until the app ran out of memory.
        val input = ByteArrayInputStream(ByteArray(1000) { 'a'.code.toByte() })
        assertThrows(FrameTooLargeException::class.java) { readBoundedLine(input, 100) }
    }

    @Test
    fun readBoundedLineAcceptsFrameExactlyAtLimit() {
        val input = ByteArrayInputStream(("a".repeat(100) + "\n").toByteArray())
        assertEquals(100, readBoundedLine(input, 100)!!.length)
    }
}
