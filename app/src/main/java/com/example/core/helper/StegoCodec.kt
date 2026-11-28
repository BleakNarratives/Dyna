package com.example.core.helper

/**
 * Benign Unicode Zero-Width Steganography Codec for MEBOARD documentation provenance,
 * spatial AR anchor signatures, and case-sensitive `/.hidefiles` metadata carriers.
 *
 * Encodes payload bits after a sentinel marker using `\u200B` (0) and `\u200C` (1)
 * terminated by `\u200D`, keeping visible Markdown text completely intact while allowing
 * full inspection or stripping at any time.
 */
object StegoCodec {
    private const val BIT_ZERO = '\u200B'
    private const val BIT_ONE = '\u200C'
    private const val MARKER = "\u200D\u200B\u200D"

    fun encodeWatermark(visibleText: String, hiddenPayload: String): String {
        val cleanVisible = stripWatermark(visibleText)
        if (hiddenPayload.isBlank()) return cleanVisible
        val bytes = hiddenPayload.toByteArray(Charsets.UTF_8)
        val encoded = buildString(bytes.size * 8 + MARKER.length * 2) {
            append(MARKER)
            for (b in bytes) {
                val unsigned = b.toInt() and 0xFF
                for (bit in 7 downTo 0) {
                    append(if (((unsigned ushr bit) and 1) == 1) BIT_ONE else BIT_ZERO)
                }
            }
            append(MARKER)
        }
        return cleanVisible + encoded
    }

    fun decodeWatermark(text: String): String? {
        val startIdx = text.indexOf(MARKER)
        if (startIdx < 0) return null
        val payloadStart = startIdx + MARKER.length
        val endIdx = text.indexOf(MARKER, startIndex = payloadStart)
        if (endIdx <= payloadStart) return null

        val bits = text.substring(payloadStart, endIdx)
        if (bits.length % 8 != 0) return null
        val bytes = ByteArray(bits.length / 8)
        for (i in bytes.indices) {
            var value = 0
            for (bit in 0 until 8) {
                val ch = bits[i * 8 + bit]
                value = (value shl 1) or when (ch) {
                    BIT_ONE -> 1
                    BIT_ZERO -> 0
                    else -> return null
                }
            }
            bytes[i] = value.toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }

    fun stripWatermark(text: String): String {
        val startIdx = text.indexOf(MARKER)
        if (startIdx < 0) return text
        val endIdx = text.indexOf(MARKER, startIndex = startIdx + MARKER.length)
        return if (endIdx >= 0) {
            text.removeRange(startIdx, endIdx + MARKER.length)
        } else {
            text
        }
    }

    fun hasWatermark(text: String): Boolean = decodeWatermark(text) != null
}
