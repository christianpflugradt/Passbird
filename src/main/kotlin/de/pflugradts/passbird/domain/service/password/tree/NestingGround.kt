package de.pflugradts.passbird.domain.service.password.tree

import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestStateMover
import de.pflugradts.passbird.domain.service.nest.NestStateView
import java.util.function.Predicate

class NestingGround private constructor(
    private val tree: PasswordTree,
    private val eventRegistry: EventRegistry,
    eggIdMemoryEnabled: Boolean,
) : EggRepository,
    NestStateMover,
    FavoriteStore by FavoriteRegistry(tree),
    MemoryStore by MemoryRegistry(tree, eggIdMemoryEnabled) {

    constructor(
        eggIdMemoryEnabled: Boolean,
        passwordTreeAdapterPort: PasswordTreeAdapterPort,
        nestStateView: NestStateView,
        eventRegistry: EventRegistry,
    ) : this(PasswordTree(passwordTreeAdapterPort, nestStateView, eventRegistry), eventRegistry, eggIdMemoryEnabled)

    override fun add(egg: Egg) {
        eventRegistry.register(egg)
        tree.eggs.add(egg)
        updateMemory(egg, sync = false)
    }
    override fun delete(egg: Egg) {
        tree.eggs.remove(egg)
        eventRegistry.deregister(egg)
    }
    override fun sync(): TryResult<Unit> = tree.sync()
    override fun findAll(slot: Slot) = createEggStreamSupplier(inNest(slot)).get()
    override fun findAll() = createEggStreamSupplier(inNest(tree.currentNestSlot)).get()
    override fun findAllIncludingTrashed(slot: Slot) = createEggStreamSupplier(inNest(slot), includeTrashed = true).get()
    override fun findAllIncludingTrashed() = createEggStreamSupplier(inNest(tree.currentNestSlot), includeTrashed = true).get()
    override fun findAllTrashed() = createEggStreamSupplier(Predicate(Egg::isTrashed), includeTrashed = true).get()
    override fun moveNest(from: Slot, to: Slot) {
        tree.moveNest(from, to)
    }
    private fun createEggStreamSupplier(predicate: Predicate<Egg>, includeTrashed: Boolean = false) = EggStreamSupplier({
        tree.eggs.stream()
            .filter(predicate)
            .filter { egg -> includeTrashed || !egg.isTrashed() }
    })
}

private fun inNest(slot: Slot) = Predicate<Egg> { it.associatedNest() == slot }
