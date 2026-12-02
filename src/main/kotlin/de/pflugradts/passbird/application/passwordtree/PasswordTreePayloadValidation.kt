package de.pflugradts.passbird.application.passwordtree

import de.pflugradts.passbird.application.util.readInt
import de.pflugradts.passbird.domain.model.slot.Slot

internal fun validatePayloadEnvelope(bytes: ByteArray) {
    if (bytes.size < signatureSize() + CHECKSUM_BYTES) {
        throwUnsupportedPasswordTreeFormat()
    }
}

internal fun payloadContentEnd(bytes: ByteArray) = bytes.size - CHECKSUM_BYTES

internal fun readPayloadInt(bytes: ByteArray, offset: Int, limitExclusive: Int = bytes.size): Int {
    validatePayloadRange(bytes = bytes, offset = offset, size = Integer.BYTES, limitExclusive = limitExclusive)
    return readInt(bytes, offset)
}

internal fun readPayloadSize(bytes: ByteArray, offset: Int, limitExclusive: Int = bytes.size): Int =
    readPayloadInt(bytes, offset, limitExclusive).also { value ->
        if (value < 0) {
            throwUnsupportedPasswordTreeFormat()
        }
    }

internal fun readPayloadBytes(bytes: ByteArray, offset: Int, size: Int, limitExclusive: Int = bytes.size): ByteArray {
    validatePayloadRange(bytes = bytes, offset = offset, size = size, limitExclusive = limitExclusive)
    return bytes.copyOfRange(offset, offset + size)
}

internal fun validatePayloadRange(bytes: ByteArray, offset: Int, size: Int, limitExclusive: Int = bytes.size) {
    if (offset < 0 || size < 0) {
        throwUnsupportedPasswordTreeFormat()
    }
    if (limitExclusive < 0 || limitExclusive > bytes.size) {
        throwUnsupportedPasswordTreeFormat()
    }
    if (offset > limitExclusive - size) {
        throwUnsupportedPasswordTreeFormat()
    }
}

internal fun validatePayloadEnd(offset: Int, endExclusive: Int) {
    if (offset != endExclusive) {
        throwUnsupportedPasswordTreeFormat()
    }
}

internal fun storedEggNestSlot(index: Int): Slot {
    if (index != Slot.DEFAULT.index() && index !in Slot.FIRST_SLOT..Slot.LAST_SLOT) {
        throwUnsupportedPasswordTreeFormat()
    }
    return Slot.slotAt(index)
}

internal fun storedTrashFlag(value: Int): Boolean {
    if (value !in 0..1) {
        throwUnsupportedPasswordTreeFormat()
    }
    return value == 1
}

internal fun throwUnsupportedPasswordTreeFormat(): Nothing = error("Unsupported password tree format.")
