package de.pflugradts.passbird.adapter.exchange

import de.pflugradts.passbird.application.util.withScrambledBytes
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf

internal fun canonicalBase32(secret: Shell): Shell =
    withScrambledBytes(ByteArray((secret.size * BITS_PER_BYTE + BITS_PER_BASE32_CHAR - 1) / BITS_PER_BASE32_CHAR)) { encoded ->
        var buffer = 0
        var bits = 0
        var size = 0
        for (byte in secret) {
            buffer = buffer shl BITS_PER_BYTE or (byte.toInt() and BYTE_MASK)
            bits += BITS_PER_BYTE
            while (bits >= BITS_PER_BASE32_CHAR) {
                bits -= BITS_PER_BASE32_CHAR
                encoded[size++] = BASE32[buffer shr bits and BASE32_INDEX_MASK]
            }
        }
        if (bits > 0) encoded[size++] = BASE32[buffer shl BITS_PER_BASE32_CHAR - bits and BASE32_INDEX_MASK]
        withScrambledBytes(encoded.copyOf(size)) { shellOf(it) }
    }

internal fun decodeCanonicalBase32(encoded: Shell): Shell {
    require(encoded.isNotEmpty) { "Empty Base32 secret" }
    require(encoded.size % BASE32_BLOCK_SIZE !in INVALID_BASE32_BLOCK_REMAINDERS) { INVALID_BASE32_SECRET }
    return withScrambledBytes(ByteArray(encoded.size * BITS_PER_BASE32_CHAR / BITS_PER_BYTE)) { decoded ->
        var buffer = 0
        var bits = 0
        var size = 0
        for (byte in encoded) {
            val value = byte.base32Value()
            require(value >= 0) { INVALID_BASE32_SECRET }
            buffer = buffer shl BITS_PER_BASE32_CHAR or value
            bits += BITS_PER_BASE32_CHAR
            while (bits >= BITS_PER_BYTE) {
                bits -= BITS_PER_BYTE
                decoded[size++] = (buffer shr bits).toByte()
            }
        }
        require(bits == 0 || buffer and (1 shl bits) - 1 == 0) { INVALID_BASE32_SECRET }
        withScrambledBytes(decoded.copyOf(size)) { shellOf(it) }
    }
}

private fun Byte.base32Value(): Int = when (val code = toInt() and BYTE_MASK) {
    in 'A'.code..'Z'.code -> code - 'A'.code
    in '2'.code..'7'.code -> code - '2'.code + BASE32_DIGIT_OFFSET
    else -> -1
}

private val BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".encodeToByteArray()
private const val INVALID_BASE32_SECRET = "Invalid Base32 secret"
private const val BITS_PER_BYTE = 8
private const val BITS_PER_BASE32_CHAR = 5
private const val BASE32_INDEX_MASK = 31
private const val BASE32_BLOCK_SIZE = 8
private const val BASE32_DIGIT_OFFSET = 26
private val INVALID_BASE32_BLOCK_REMAINDERS = setOf(1, 3, 6)
private const val BYTE_MASK = 0xff
