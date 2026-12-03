package io.github.jeiel85.offlinechat.network

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Wire packet exchanged over the local TCP socket. One packet is one JSON object on a single line.
 *
 * The format is a flat JSON object whose values are all strings except [ttl]. Encoding escapes
 * every character JSON requires (quotes, backslashes, control characters such as newlines), so a
 * sender name or reaction can never break the line framing or bleed into another field.
 */
class SocketPacket(
    val type: String, // "KEY_EXCHANGE", "CHAT_MESSAGE", "RECEIPT", ...
    val senderId: String,
    val senderName: String,
    val messageId: String = "",
    val encryptedData: String = "",
    val encryptedAesKey: String = "",
    val iv: String = "",
    val status: String = "", // "DELIVERED" or "READ"
    val recipientId: String = "", // To support multi-hop relaying
    val ttl: Int = DEFAULT_TTL // Remaining relay hops; prevents endless forwarding loops
) {
    fun toJson(): String {
        val fields = listOf(
            "type" to type,
            "senderId" to senderId,
            "senderName" to senderName,
            "messageId" to messageId,
            "encryptedData" to encryptedData,
            "encryptedAesKey" to encryptedAesKey,
            "iv" to iv,
            "status" to status,
            "recipientId" to recipientId
        )
        val sb = StringBuilder("{")
        for ((key, value) in fields) {
            sb.append('"').append(key).append("\":")
            appendQuoted(sb, value)
            sb.append(',')
        }
        sb.append("\"ttl\":").append(ttl)
        sb.append('}')
        return sb.toString()
    }

    /** Copy used when relaying: one hop is consumed. */
    fun forwarded(): SocketPacket = SocketPacket(
        type, senderId, senderName, messageId, encryptedData, encryptedAesKey, iv, status, recipientId, ttl - 1
    )

    companion object {
        const val DEFAULT_TTL = 4
        const val MAX_TTL = 8

        /**
         * Upper bound for a single packet line in bytes. A 2048-bit RSA public key or wrapped AES
         * key is well under 1 KiB in Base64, so this leaves ample room for chat text while keeping
         * a misbehaving peer from exhausting memory with an endless line.
         */
        const val MAX_FRAME_BYTES = 256 * 1024

        /**
         * Parses a packet line. Throws [MalformedPacketException] when the line is not a flat JSON
         * object of the expected shape, instead of silently producing a half-filled packet.
         */
        fun fromJson(json: String): SocketPacket {
            val values = FlatJsonParser(json).parseObject()
            fun str(key: String): String = when (val v = values[key]) {
                null -> ""
                is String -> v
                else -> throw MalformedPacketException("Field '$key' must be a string")
            }
            val ttl = when (val v = values["ttl"]) {
                null -> DEFAULT_TTL // Packets from older builds carry no TTL
                is Long -> v.coerceIn(0L, MAX_TTL.toLong()).toInt()
                else -> throw MalformedPacketException("Field 'ttl' must be a number")
            }
            return SocketPacket(
                type = str("type"),
                senderId = str("senderId"),
                senderName = str("senderName"),
                messageId = str("messageId"),
                encryptedData = str("encryptedData"),
                encryptedAesKey = str("encryptedAesKey"),
                iv = str("iv"),
                status = str("status"),
                recipientId = str("recipientId"),
                ttl = ttl
            )
        }

        private fun appendQuoted(sb: StringBuilder, value: String) {
            sb.append('"')
            for (c in value) {
                when (c) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    else -> if (c < ' ' || c == ' ' || c == ' ') {
                        sb.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(c)
                    }
                }
            }
            sb.append('"')
        }
    }
}

class MalformedPacketException(message: String) : Exception(message)

class FrameTooLargeException(limit: Int) : IOException("Incoming packet exceeds $limit bytes")

/**
 * Reads one '\n'-terminated UTF-8 line, refusing to buffer more than [maxBytes].
 * Returns null when the stream ends before any byte is read. A trailing '\r' is dropped.
 */
fun readBoundedLine(input: InputStream, maxBytes: Int = SocketPacket.MAX_FRAME_BYTES): String? {
    val buffer = ByteArrayOutputStream()
    while (true) {
        val b = input.read()
        if (b == -1) {
            return if (buffer.size() == 0) null else buffer.toString(Charsets.UTF_8.name()).removeSuffix("\r")
        }
        if (b == '\n'.code) {
            return buffer.toString(Charsets.UTF_8.name()).removeSuffix("\r")
        }
        if (buffer.size() >= maxBytes) throw FrameTooLargeException(maxBytes)
        buffer.write(b)
    }
}

/** Minimal parser for a flat JSON object with string and integer values. */
private class FlatJsonParser(private val s: String) {
    private var i = 0

    fun parseObject(): Map<String, Any> {
        val result = HashMap<String, Any>()
        skipWs()
        expect('{')
        skipWs()
        if (peek() == '}') {
            i++
        } else {
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                skipWs()
                val value: Any = when (peek()) {
                    '"' -> parseString()
                    else -> parseInteger()
                }
                result[key] = value
                skipWs()
                when (next()) {
                    ',' -> continue
                    '}' -> break
                    else -> throw MalformedPacketException("Expected ',' or '}' at ${i - 1}")
                }
            }
        }
        skipWs()
        if (i != s.length) throw MalformedPacketException("Trailing data after packet object")
        return result
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (true) {
            val c = next()
            when {
                c == '"' -> return sb.toString()
                c == '\\' -> when (val e = next()) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 4 > s.length) throw MalformedPacketException("Truncated unicode escape")
                        val code = s.substring(i, i + 4).toIntOrNull(16)
                            ?: throw MalformedPacketException("Invalid unicode escape")
                        sb.append(code.toChar())
                        i += 4
                    }
                    else -> throw MalformedPacketException("Invalid escape '\\$e'")
                }
                c < ' ' -> throw MalformedPacketException("Unescaped control character in string")
                else -> sb.append(c)
            }
        }
    }

    private fun parseInteger(): Long {
        val start = i
        if (peek() == '-') i++
        while (i < s.length && s[i].isDigit()) i++
        val token = s.substring(start, i)
        return token.toLongOrNull() ?: throw MalformedPacketException("Expected string or integer at $start")
    }

    private fun skipWs() {
        while (i < s.length && s[i].isWhitespace()) i++
    }

    private fun peek(): Char {
        if (i >= s.length) throw MalformedPacketException("Unexpected end of packet")
        return s[i]
    }

    private fun next(): Char = peek().also { i++ }

    private fun expect(c: Char) {
        if (next() != c) throw MalformedPacketException("Expected '$c' at ${i - 1}")
    }
}
