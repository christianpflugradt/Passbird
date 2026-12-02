package de.pflugradts.passbird.domain.service.password.tree

import de.pflugradts.kotlinextensions.MutableOption
import de.pflugradts.kotlinextensions.MutableOption.Companion.mutableOptionOf
import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.egg.EggIdFavorites
import de.pflugradts.passbird.domain.model.egg.EggIdMemory
import de.pflugradts.passbird.domain.model.egg.FavoriteMap
import de.pflugradts.passbird.domain.model.egg.MemoryMap
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestStateView

internal class PasswordTree(
    private val passwordTreeAdapterPort: PasswordTreeAdapterPort,
    private val nestStateView: NestStateView,
    private val eventRegistry: EventRegistry,
) {
    private val lazyFavorites: MutableOption<FavoriteMap> = mutableOptionOf()
    private val lazyMemory: MutableOption<MemoryMap> = mutableOptionOf()
    private val lazyEggs: MutableOption<MutableList<Egg>> = mutableOptionOf()
    private var lastSyncedSnapshot: PasswordTreeState? = null
    val favorites: FavoriteMap get() = initializeIfEmpty().run { lazyFavorites.get() }
    val memory: MemoryMap get() = initializeIfEmpty().run { lazyMemory.get() }
    val eggs: MutableList<Egg> get() = initializeIfEmpty().run { lazyEggs.get() }
    val currentNestSlot get() = nestStateView.currentNestSlot()

    private fun initializeIfEmpty() {
        if (lazyEggs.isEmpty) {
            val initialState = passwordTreeAdapterPort.restore()
            lazyEggs.set(initialState.get().toList().toMutableList())
            lazyFavorites.set(initialState.favorites())
            lazyMemory.set(initialState.memory())
            lazyEggs.get().forEach { egg ->
                egg.clearDomainEvents()
                eventRegistry.register(egg)
            }
            lastSyncedSnapshot = snapshot()
        }
    }

    fun sync(): TryResult<Unit> {
        discardFavoritesForEmptyNests()
        val snapshot = snapshot()
        return passwordTreeAdapterPort.sync(snapshot.toEggStreamSupplier())
            .onSuccess { lastSyncedSnapshot = snapshot }
            .onFailure { restoreLastSyncedSnapshot() }
    }

    fun moveNest(from: Slot, to: Slot) {
        eggs.filter { it.associatedNest() == from }.forEach { egg ->
            egg.moveToNestAt(to)
            egg.clearDomainEvents()
        }
        favorites[to].set(favorites[from].get().copy())
        favorites[from].set(EggIdFavorites())
        memory[to].set(memory[from].get().copy())
        memory[from].set(EggIdMemory())
    }

    private fun discardFavoritesForEmptyNests() {
        nestStateView.snapshot().forEachIndexed { index, shell ->
            if (shell.isEmpty) {
                favorites[Slot.slotAt(index + 1)].set(EggIdFavorites())
            }
        }
    }

    private fun snapshot() = PasswordTreeState(
        eggs = eggs.map(Egg::copy),
        memory = memory.copyUsing(EggIdMemory::copy),
        favorites = favorites.copyUsing(EggIdFavorites::copy),
        nests = nestStateView.snapshot(),
    )

    private fun restoreLastSyncedSnapshot() {
        lastSyncedSnapshot?.let { snapshot ->
            eggs.forEach(eventRegistry::deregister)
            eventRegistry.clearEvents()
            lazyEggs.set(snapshot.eggs.map(Egg::copy).toMutableList())
            lazyMemory.set(snapshot.memory.copyUsing(EggIdMemory::copy))
            lazyFavorites.set(snapshot.favorites.copyUsing(EggIdFavorites::copy))
            lazyEggs.get().forEach(eventRegistry::register)
        }
    }
}

private data class PasswordTreeState(
    val eggs: List<Egg>,
    val memory: MemoryMap,
    val favorites: FavoriteMap,
    val nests: List<Shell>,
) {
    fun toEggStreamSupplier() = EggStreamSupplier(
        delegate = { eggs.map(Egg::copy).stream() },
        memory = memory,
        favorites = favorites,
        nests = nests,
    )
}
