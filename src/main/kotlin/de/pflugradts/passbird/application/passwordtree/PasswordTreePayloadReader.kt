package de.pflugradts.passbird.application.passwordtree
import de.pflugradts.kotlinextensions.MutableOption
import de.pflugradts.kotlinextensions.MutableOption.Companion.mutableOptionOf
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.failure.ChecksumFailure
import de.pflugradts.passbird.application.failure.SignatureCheckFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.application.util.FAILURE_EXIT_STATUS
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.application.util.scramble
import de.pflugradts.passbird.application.yolk.totpAlgorithmAtOrdinal
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.egg.Egg.Companion.createEgg
import de.pflugradts.passbird.domain.model.egg.EggDetails
import de.pflugradts.passbird.domain.model.egg.EggIdFavorites
import de.pflugradts.passbird.domain.model.egg.EggIdMemory
import de.pflugradts.passbird.domain.model.egg.FavoriteMap
import de.pflugradts.passbird.domain.model.egg.MemoryMap
import de.pflugradts.passbird.domain.model.egg.Protein
import de.pflugradts.passbird.domain.model.egg.Protein.Companion.createProtein
import de.pflugradts.passbird.domain.model.egg.TrashState
import de.pflugradts.passbird.domain.model.egg.Yolk
import de.pflugradts.passbird.domain.model.egg.Yolk.Companion.createYolk
import de.pflugradts.passbird.domain.model.shell.EncryptedShell
import de.pflugradts.passbird.domain.model.shell.EncryptedShell.Companion.encryptedShellOf
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slots
import de.pflugradts.passbird.domain.model.slot.Slots.Companion.slotIterator
import de.pflugradts.passbird.domain.service.password.tree.emptyMemory
import java.util.ArrayDeque
class PasswordTreePayloadReader(
    private val configuration: ReadableConfiguration,
    private val systemOperation: SystemOperation,
) {
    private val eggIdMemoryEnabled get() = with(configuration.domain.eggIdMemory) { enabled && persisted }
    fun read(shell: Shell): PasswordTreeSnapshot {
        val byteArray = shell.toByteArray()
        try {
            return if (byteArray.isEmpty()) PasswordTreeSnapshot() else readPayload(byteArray)
        } finally {
            byteArray.scramble()
        }
    }

    private fun readPayload(byteArray: ByteArray): PasswordTreeSnapshot {
        validatePayloadEnvelope(byteArray)
        return if (!verifySignature(byteArray) || !verifyChecksum(byteArray)) PasswordTreeSnapshot() else parsePayload(byteArray)
    }

    private fun parsePayload(byteArray: ByteArray): PasswordTreeSnapshot {
        var offset = signatureSize()
        val payloadVersion = if (
            readPayloadInt(byteArray, offset, payloadContentEnd(byteArray)) == currentPasswordTreePayloadFormatMarker()
        ) {
            offset += Integer.BYTES
            readPayloadInt(byteArray, offset, payloadContentEnd(byteArray)).also { version ->
                offset += Integer.BYTES
                if (version != CURRENT_PASSWORD_TREE_PAYLOAD_VERSION) {
                    throwUnsupportedPasswordTreeFormat()
                }
            }
        } else {
            0
        }
        val payloadEnd = payloadContentEnd(byteArray)
        val memory = if (isPlaceholder(
                readPayloadBytes(bytes = byteArray, offset = offset, size = placeHolder().size, limitExclusive = payloadEnd),
            )
        ) {
            validatePayloadRange(
                bytes = byteArray,
                offset = offset,
                size = Slot.CAPACITY * placeHolder().size,
                limitExclusive = payloadEnd,
            )
            repeat(Slot.CAPACITY) {
                offset += placeHolder().size
            }
            emptyMemory()
        } else {
            val (incrementedOffset, retrievedMemory) = retrieveMemory(byteArray, offset)
            offset = incrementedOffset
            if (eggIdMemoryEnabled) retrievedMemory else emptyMemory()
        }
        val (incrementedFavoriteOffset, favorites) = retrieveFavorites(byteArray, offset)
        offset = incrementedFavoriteOffset
        val (nests, incrementedNestOffset) = retrieveNests(byteArray, offset)
        offset = incrementedNestOffset
        val eggs = ArrayDeque<Egg>()
        while (offset < payloadEnd) {
            val (egg, newOffset) = byteArray.asEgg(offset, payloadVersion >= CURRENT_PASSWORD_TREE_PAYLOAD_VERSION)
            eggs.add(egg)
            offset = newOffset
        }
        validatePayloadEnd(offset, payloadEnd)
        return PasswordTreeSnapshot(eggs = eggs.toList(), favorites = favorites, memory = memory, nests = nests)
    }
    private fun verifySignature(bytes: ByteArray): Boolean {
        val expectedSignature = signature()
        val actualSignature = readPayloadBytes(bytes, 0, signatureSize())
        try {
            if (!expectedSignature.contentEquals(actualSignature)) {
                val critical = configuration.adapter.passwordTree.verifySignature
                val actualSignatureShell = shellOf(actualSignature)
                try {
                    reportFailure(SignatureCheckFailure(actualSignatureShell, critical))
                } finally {
                    actualSignatureShell.scramble()
                }
                if (critical) {
                    systemOperation.exit(FAILURE_EXIT_STATUS)
                    return false
                }
            }
            return true
        } finally {
            actualSignature.scramble()
        }
    }
    private fun verifyChecksum(bytes: ByteArray): Boolean {
        val contentSize = calcActualContentSize(bytes.size)
        val expectedChecksum = if (contentSize > 0) {
            val checksumSource =
                readPayloadBytes(bytes = bytes, offset = signatureSize(), size = contentSize, limitExclusive = payloadContentEnd(bytes))
            try {
                checksum(checksumSource)
            } finally {
                checksumSource.scramble()
            }
        } else {
            0x0
        }
        val actualCheckSum = bytes[bytes.size - 1]
        if (expectedChecksum != actualCheckSum) {
            val critical = configuration.adapter.passwordTree.verifyChecksum
            reportFailure(ChecksumFailure(actualCheckSum, expectedChecksum, critical))
            if (critical) {
                systemOperation.exit(FAILURE_EXIT_STATUS)
                return false
            }
        }
        return true
    }
    private fun retrieveNests(bytes: ByteArray, offset: Int): Pair<List<Shell>, Int> {
        var incrementedOffset = offset
        val nests = ArrayList<Shell>(Slot.CAPACITY)
        repeat(Slot.CAPACITY) {
            val (nestShell, consumedBytes) = bytes.asNestShell(incrementedOffset)
            nests.add(nestShell)
            incrementedOffset += consumedBytes
        }
        return Pair(nests, incrementedOffset)
    }
    private fun calcActualContentSize(totalSize: Int) = totalSize - signatureSize() - CHECKSUM_BYTES
    private fun ByteArray.asNestShell(offset: Int): Pair<Shell, Int> {
        val payloadEnd = payloadContentEnd(this)
        var incrementedOffset = offset
        val nestSize = readPayloadSize(this, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val result = if (nestSize > 0) {
            val nestBytes = readPayloadBytes(bytes = this, offset = incrementedOffset, size = nestSize, limitExclusive = payloadEnd)
            incrementedOffset += nestBytes.size
            nestBytes.toShellAndScramble()
        } else {
            Shell.emptyShell()
        }
        return Pair(result, incrementedOffset - offset)
    }
    private fun ByteArray.asEgg(offset: Int, hasTrashMetadata: Boolean): Pair<Egg, Int> {
        val payloadEnd = payloadContentEnd(this)
        var incrementedOffset = offset
        val nestSlot = storedEggNestSlot(readPayloadInt(this, incrementedOffset, payloadEnd))
        incrementedOffset += Integer.BYTES
        val (trashed, deletionEpochDay, offsetAfterTrash) = if (hasTrashMetadata) {
            asTrashMetadata(incrementedOffset, payloadEnd)
        } else {
            Triple(false, 0, incrementedOffset)
        }
        incrementedOffset = offsetAfterTrash
        val eggIdSize = readPayloadSize(this, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val eggIdShell = readPayloadBytes(
            bytes = this,
            offset = incrementedOffset,
            size = eggIdSize,
            limitExclusive = payloadEnd,
        ).toEncryptedShellAndScramble()
        incrementedOffset += eggIdSize
        val passwordSize = readPayloadSize(this, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val passwordShell = readPayloadBytes(
            bytes = this,
            offset = incrementedOffset,
            size = passwordSize,
            limitExclusive = payloadEnd,
        ).toEncryptedShellAndScramble()
        incrementedOffset += passwordSize
        try {
            val proteins = (0..9).map {
                val (protein, offsetAfterProtein) = asProtein(incrementedOffset, payloadEnd)
                incrementedOffset = offsetAfterProtein
                protein
            }
            val yolk = yolkOption(this, incrementedOffset, payloadEnd)
            incrementedOffset = yolk.second
            return Pair(
                createEgg(
                    slot = nestSlot,
                    eggIdShell = eggIdShell,
                    passwordShell = passwordShell,
                    details = EggDetails(
                        proteins = proteins,
                        yolk = yolk.first,
                        trashState = TrashState(trashed = trashed, deletionEpochDay = deletionEpochDay),
                    ),
                ),
                incrementedOffset,
            )
        } finally {
            eggIdShell.scramble()
            passwordShell.scramble()
        }
    }
    private fun ByteArray.asTrashMetadata(offset: Int, payloadEnd: Int): Triple<Boolean, Int, Int> {
        var incrementedOffset = offset
        val flag = readPayloadInt(this, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val trashed = storedTrashFlag(flag)
        val deletionEpochDay = readPayloadInt(this, incrementedOffset, payloadEnd).also { value ->
            incrementedOffset += Integer.BYTES
            require(value >= 0) { throwUnsupportedPasswordTreeFormat() }
        }
        return Triple(trashed, deletionEpochDay, incrementedOffset)
    }

    private fun ByteArray.asProtein(offset: Int, payloadEnd: Int): Pair<MutableOption<Protein>, Int> {
        val (typeBytes, offsetAfterType) = asOptionalBytes(offset, payloadEnd)
        val (structureBytes, offsetAfterStructure) = asOptionalBytes(offsetAfterType, payloadEnd)
        return Pair(proteinOption(typeBytes, structureBytes), offsetAfterStructure)
    }

    private fun ByteArray.asOptionalBytes(offset: Int, payloadEnd: Int): Pair<ByteArray, Int> {
        val size = readPayloadSize(this, offset, payloadEnd)
        val start = offset + Integer.BYTES
        val bytes = if (size >
            0
        ) {
            readPayloadBytes(bytes = this, offset = start, size = size, limitExclusive = payloadEnd)
        } else {
            byteArrayOf()
        }
        return Pair(bytes, start + size)
    }

    private fun proteinOption(typeBytes: ByteArray, structureBytes: ByteArray): MutableOption<Protein> {
        if (typeBytes.isEmpty() || structureBytes.isEmpty()) {
            typeBytes.scramble()
            structureBytes.scramble()
            return mutableOptionOf()
        }
        val typeShell = typeBytes.toEncryptedShellAndScramble()
        val structureShell = structureBytes.toEncryptedShellAndScramble()
        try {
            return mutableOptionOf(createProtein(typeShell, structureShell))
        } finally {
            typeShell.scramble()
            structureShell.scramble()
        }
    }
    private fun yolkOption(bytes: ByteArray, offset: Int, payloadEnd: Int): Pair<MutableOption<Yolk>, Int> {
        var incrementedOffset = offset
        val secretSize = readPayloadSize(bytes, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        if (secretSize <= 0) {
            repeat(YOLK_INT_FIELDS - 1) {
                readPayloadInt(bytes, incrementedOffset, payloadEnd)
                incrementedOffset += Integer.BYTES
            }
            return Pair(mutableOptionOf(), incrementedOffset)
        }
        val secretShell = readPayloadBytes(
            bytes = bytes,
            offset = incrementedOffset,
            size = secretSize,
            limitExclusive = payloadEnd,
        ).toEncryptedShellAndScramble()
        incrementedOffset += secretSize
        val algorithmOrdinal = readPayloadInt(bytes, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val digits = readPayloadInt(bytes, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val periodSeconds = readPayloadInt(bytes, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        return try {
            val algorithm = totpAlgorithmAtOrdinal(algorithmOrdinal)
            Pair(
                mutableOptionOf(createYolk(secret = secretShell, algorithm = algorithm, digits = digits, periodSeconds = periodSeconds)),
                incrementedOffset,
            )
        } finally {
            secretShell.scramble()
        }
    }
    private fun isPlaceholder(byteArray: ByteArray): Boolean {
        val encryptedShell = byteArray.toEncryptedShellAndScramble()
        try {
            return encryptedShell == placeHolder()
        } finally {
            encryptedShell.scramble()
        }
    }
    private fun ByteArray.asMemoryEntry(offset: Int): Pair<MutableOption<EncryptedShell>, Int> {
        val payloadEnd = payloadContentEnd(this)
        var incrementedOffset = offset
        val shellSize = readPayloadSize(this, incrementedOffset, payloadEnd)
        incrementedOffset += Integer.BYTES
        val encryptedShellOption = if (shellSize > 0) {
            val shellBytes = readPayloadBytes(bytes = this, offset = incrementedOffset, size = shellSize, limitExclusive = payloadEnd)
            incrementedOffset += shellSize
            mutableOptionOf(shellBytes.toEncryptedShellAndScramble())
        } else {
            mutableOptionOf()
        }
        return Pair(encryptedShellOption, incrementedOffset)
    }
    private fun retrieveFavorites(byteArray: ByteArray, offset: Int): Pair<Int, FavoriteMap> {
        var incrementedOffset = offset
        val allFavorites = Slots<EggIdFavorites>()
        slotIterator().forEach { nestSlot ->
            val favorites = EggIdFavorites()
            slotIterator().forEach { slot ->
                val (entry, newOffset) = byteArray.asMemoryEntry(incrementedOffset)
                entry.ifPresent { shell ->
                    try {
                        favorites.assign(slot, shell)
                    } finally {
                        shell.scramble()
                    }
                }
                incrementedOffset = newOffset
            }
            allFavorites[nestSlot].set(favorites)
        }
        return Pair(incrementedOffset, allFavorites)
    }

    private fun retrieveMemory(byteArray: ByteArray, offset: Int): Pair<Int, MemoryMap> {
        var incrementedOffset = offset
        val allMemories = Slots<EggIdMemory>()
        slotIterator().forEach { nestSlot ->
            val memory = EggIdMemory()
            slotIterator().forEach { slot ->
                val (entry, newOffset) = byteArray.asMemoryEntry(incrementedOffset)
                entry.ifPresent { memory[slot].set(it) }
                incrementedOffset = newOffset
            }
            allMemories[nestSlot].set(memory)
        }
        return Pair(incrementedOffset, allMemories)
    }

    private fun ByteArray.toShellAndScramble() = try {
        shellOf(this)
    } finally {
        scramble()
    }
    private fun ByteArray.toEncryptedShellAndScramble() = try {
        encryptedShellOf(this)
    } finally {
        scramble()
    }
}
