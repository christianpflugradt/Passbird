package de.pflugradts.passbird.application.exchange

import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.passbird.application.PasswordInfo
import de.pflugradts.passbird.application.failure.ImportFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.domain.model.event.EggsImported
import de.pflugradts.passbird.domain.model.nest.Nest
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.password.PasswordService

internal class EggImporter(
    private val passwordService: PasswordService,
    private val nestService: NestService,
    private val eventRegistry: EventRegistry,
) {
    fun import(imports: List<Triple<Nest, Slot, List<PasswordInfo>>>) {
        if (imports.isEmpty()) {
            return
        }
        if (imports.any { (nest, targetSlot, _) -> nestIdentityConflicts(nest, targetSlot) }) {
            reportFailure(ImportFailure(IllegalStateException("Imported NestId does not match occupied target slot")))
        } else {
            importChecked(imports)
        }
    }

    private fun importChecked(imports: List<Triple<Nest, Slot, List<PasswordInfo>>>) {
        val currentNest = nestService.currentNest()
        val importedEggCount = try {
            importAll(imports)
        } finally {
            nestService.moveToNestAt(currentNest.slot)
        }
        if (importedEggCount != null) {
            eventRegistry.register(EggsImported(importedEggCount))
            eventRegistry.processEvents()
        }
    }

    private fun importAll(imports: List<Triple<Nest, Slot, List<PasswordInfo>>>): Int? {
        var importedEggCount = 0
        val completed = imports.all { (nest, targetSlot, passwordInfos) ->
            placeNestAndMoveTo(nest, targetSlot) &&
                passwordInfos.all { passwordInfo ->
                    importEgg(passwordInfo).also { imported -> if (imported) importedEggCount++ }
                }
        }
        return importedEggCount.takeIf { completed }
    }

    private fun placeNestAndMoveTo(nest: Nest, targetSlot: Slot): Boolean {
        val placed = !nestService.atNestSlot(targetSlot).isEmpty || nestService.place(nest.viewNestId(), targetSlot).success
        if (placed) {
            nestService.moveToNestAt(targetSlot)
        } else {
            eventRegistry.clearEvents()
        }
        return placed
    }

    private fun importEgg(passwordInfo: PasswordInfo): Boolean {
        if (putEgg(passwordInfo.first.first, passwordInfo.first.second).failure) {
            eventRegistry.clearEvents()
            return false
        }
        return importProteins(passwordInfo) && importYolk(passwordInfo)
    }

    private fun nestIdentityConflicts(nest: Nest, targetSlot: Slot) = nestService.atNestSlot(targetSlot)
        .map { deployedNest -> deployedNest.viewNestId() != nest.viewNestId() }
        .orElse(false)
    private fun importProteins(passwordInfo: PasswordInfo): Boolean = passwordInfo.second.withIndex().all { (index, shellPair) ->
        val importable = shellPair.first.isNotEmpty && shellPair.second.isNotEmpty
        !importable || proteinImported(passwordInfo, index, shellPair)
    }

    private fun proteinImported(passwordInfo: PasswordInfo, index: Int, shellPair: ShellPair): Boolean {
        val imported = putProtein(
            eggIdShell = passwordInfo.first.first,
            slot = slotAt(index),
            typeShell = shellPair.first,
            structureShell = shellPair.second,
        ).success
        if (!imported) {
            eventRegistry.clearEvents()
        }
        return imported
    }

    private fun importYolk(passwordInfo: PasswordInfo): Boolean {
        val yolk = passwordInfo.yolk ?: return true
        val eggIdShellCopy = passwordInfo.first.first.copy()
        val secretShellCopy = yolk.secret.copy()
        return try {
            if (passwordService.putYolk(
                    eggIdShell = eggIdShellCopy,
                    secretShell = secretShellCopy,
                    algorithm = yolk.algorithm,
                    digits = yolk.digits,
                    periodSeconds = yolk.periodSeconds,
                ).failure
            ) {
                eventRegistry.clearEvents()
                false
            } else {
                true
            }
        } finally {
            eggIdShellCopy.scramble()
            secretShellCopy.scramble()
        }
    }
    private fun putEgg(eggIdShell: Shell, passwordShell: Shell): TryResult<Unit> {
        val eggIdShellCopy = eggIdShell.copy()
        val passwordShellCopy = passwordShell.copy()
        return try {
            passwordService.putEgg(eggIdShellCopy, passwordShellCopy)
        } finally {
            eggIdShellCopy.scramble()
            passwordShellCopy.scramble()
        }
    }
    private fun putProtein(eggIdShell: Shell, slot: Slot, typeShell: Shell, structureShell: Shell): TryResult<Unit> {
        val eggIdShellCopy = eggIdShell.copy()
        val typeShellCopy = typeShell.copy()
        val structureShellCopy = structureShell.copy()
        return try {
            passwordService.putProtein(
                eggIdShell = eggIdShellCopy,
                slot = slot,
                typeShell = typeShellCopy,
                structureShell = structureShellCopy,
            )
        } finally {
            eggIdShellCopy.scramble()
            typeShellCopy.scramble()
            structureShellCopy.scramble()
        }
    }
}
