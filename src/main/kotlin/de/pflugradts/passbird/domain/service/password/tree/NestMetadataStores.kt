package de.pflugradts.passbird.domain.service.password.tree

import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.egg.EggIdFavorites
import de.pflugradts.passbird.domain.model.shell.EncryptedShell
import de.pflugradts.passbird.domain.model.slot.Slot

internal class FavoriteRegistry(private val tree: PasswordTree) : FavoriteStore {
    override fun favorites(slot: Slot) = tree.favorites[slot].get().copy()
    override fun favorites() = favorites(tree.currentNestSlot)
    override fun putFavorite(slot: Slot, encryptedShell: EncryptedShell) {
        tree.favorites[tree.currentNestSlot].get().assign(slot, encryptedShell)
    }
    override fun discardFavorite(slot: Slot) {
        tree.favorites[tree.currentNestSlot].get().discard(slot)
    }
    override fun discardFavorites(nestSlot: Slot, encryptedShell: EncryptedShell) {
        tree.favorites[nestSlot].get().discard(encryptedShell)
    }
    override fun discardFavorites(nestSlot: Slot) {
        tree.favorites[nestSlot].set(EggIdFavorites())
    }
    override fun renameFavorites(nestSlot: Slot, from: EncryptedShell, to: EncryptedShell) {
        tree.favorites[nestSlot].get().rename(from, to)
    }
}

internal class MemoryRegistry(private val tree: PasswordTree, private val eggIdMemoryEnabled: Boolean) : MemoryStore {
    override fun memory() = tree.memory[tree.currentNestSlot].get().copy()
    override fun discardMemory(nestSlot: Slot, encryptedShell: EncryptedShell) {
        tree.memory[nestSlot].get().discard(encryptedShell)
    }
    override fun renameMemory(nestSlot: Slot, from: EncryptedShell, to: EncryptedShell) {
        tree.memory[nestSlot].get().rename(from, to)
    }
    override fun updateMemory(mostRecentEgg: Egg, duplicate: EncryptedShell?, sync: Boolean) {
        if (eggIdMemoryEnabled) {
            tree.memory[tree.currentNestSlot].get().memorize(mostRecentEgg.viewEggId(), duplicate)
            if (sync) tree.sync()
        }
    }
}
