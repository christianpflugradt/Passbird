package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.kotlinextensions.MutableOption
import de.pflugradts.passbird.domain.model.shell.EncryptedShell
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slots

typealias MemoryMap = Slots<EggIdMemory>

class EggIdMemory : Slots<EncryptedShell>() {
    fun memorize(encryptedShell: EncryptedShell, duplicate: EncryptedShell?) {
        val duplicateIndex = firstIndexOrNull { it.map { item -> item == duplicate }.orElse(false) }
        val startIndex = duplicateIndex ?: firstIndexOrNull { it.isEmpty } ?: Slot.S9.index()
        for (index in startIndex downTo 1) {
            this[index].set(this[index - 1].get())
        }
        this[0].set(encryptedShell)
    }

    fun discard(encryptedShell: EncryptedShell) {
        val startIndex = firstIndexOrNull { it.map { item -> item == encryptedShell }.orElse(false) }
        if (startIndex != null) {
            for (index in startIndex until Slot.S9.index()) {
                this[index].set(this[index + 1].orNull())
            }
            this[Slot.S9].set(null)
        }
    }

    fun rename(from: EncryptedShell, to: EncryptedShell) {
        forEach { item ->
            if (item.map { it == from }.orElse(false)) {
                item.set(to.copy())
            }
        }
    }

    private fun firstIndexOrNull(predicate: (MutableOption<EncryptedShell>) -> Boolean) = indexOfFirst(predicate).takeIf { it != -1 }

    fun copy() = EggIdMemory().apply { this@EggIdMemory.forEachIndexed { index, item -> this[index] = item.map(EncryptedShell::copy) } }
}
