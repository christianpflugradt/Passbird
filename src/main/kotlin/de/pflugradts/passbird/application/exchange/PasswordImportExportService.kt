package de.pflugradts.passbird.application.exchange
import de.pflugradts.kotlinextensions.Option
import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.passbird.application.PasswordInfo
import de.pflugradts.passbird.application.PasswordInfoMap
import de.pflugradts.passbird.application.PasswordYolkInfo
import de.pflugradts.passbird.application.failure.ImportFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.domain.model.event.EggsExported
import de.pflugradts.passbird.domain.model.event.EggsImported
import de.pflugradts.passbird.domain.model.nest.Nest
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.emptyShell
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.password.PasswordService
class PasswordImportExportService(
    private val exchangeFactory: ExchangeFactory,
    private val passwordService: PasswordService,
    private val nestService: NestService,
    private val eventRegistry: EventRegistry,
) : ImportExportService {
    override fun peekImportEggIdShells(password: CharArray): TryResult<ShellMap> = receiveImportData(password).map { eggsByNest ->
        try {
            toShellMap(eggsByNest)
        } finally {
            eggsByNest.scrambleShells()
        }
    }
    override fun peekImportNests(password: CharArray): TryResult<List<ImportNestPreview>> = receiveImportData(password).map { eggsByNest ->
        try {
            eggsByNest.entries.map { (nest, passwordInfos) ->
                ImportNestPreview(
                    nestId = nest.viewNestId(),
                    slot = nest.slot,
                    eggIds = passwordInfos.map { passwordInfo -> passwordInfo.first.first.copy() },
                )
            }
        } finally {
            eggsByNest.scrambleShells()
        }
    }
    override fun importEggs(password: CharArray) {
        receiveImportData(password).onSuccess { eggsByNest ->
            try {
                importEggs(eggsByNest)
            } finally {
                eggsByNest.scrambleShells()
            }
        }
    }
    override fun importEggs(sourceSlot: Slot, targetSlot: Slot, password: CharArray) {
        receiveImportData(password).onSuccess { eggsByNest ->
            try {
                eggsByNest.entries.firstOrNull { (nest, _) -> nest.slot == sourceSlot }?.let { (nest, passwordInfos) ->
                    importEggs(listOf(Triple(nest, targetSlot, passwordInfos)))
                }
            } finally {
                eggsByNest.scrambleShells()
            }
        }
    }
    override fun exportEggs(password: CharArray) = exportEggs(allNestSlots(), password)
    override fun exportEggs(slots: Set<Slot>, password: CharArray): Boolean {
        if (slots.isEmpty()) {
            return false
        }
        val currentNest = nestService.currentNest()
        val eggsByNest = mutableMapOf<Nest, List<PasswordInfo>>()
        try {
            try {
                nestService.all(includeDefault = true)
                    .filter { it.isPresent }
                    .map { it.get() }
                    .filter { it.slot in slots }
                    .forEach { nest ->
                        nestService.moveToNestAt(nest.slot)
                        eggsByNest[nest] = passwordService.findAllEggIds()
                            .map { eggId ->
                                PasswordInfo(
                                    first = ShellPair(eggId, passwordService.viewPassword(eggId).get()),
                                    second = passwordService.viewProteinTypes(eggId).toShellList()
                                        .zip(passwordService.viewProteinStructures(eggId).toShellList()),
                                    yolk = passwordService.viewYolk(eggId).orNull()?.let { yolk ->
                                        PasswordYolkInfo(
                                            secret = yolk.secret,
                                            algorithm = yolk.algorithm,
                                            digits = yolk.digits,
                                            periodSeconds = yolk.periodSeconds,
                                        )
                                    },
                                )
                            }
                            .toList()
                    }
            } finally {
                nestService.moveToNestAt(currentNest.slot)
            }
            var exported = false
            exchangeFactory.createPasswordExchange().send(eggsByNest, password).onSuccess {
                eventRegistry.register(EggsExported(eggsByNest.values.sumOf { infos -> infos.size }))
                eventRegistry.processEvents()
                exported = true
            }
            return exported
        } finally {
            eggsByNest.scrambleShells()
        }
    }
    private fun PasswordInfoMap.scrambleShells() {
        values.flatten().forEach { entry ->
            entry.first.first.scramble()
            entry.first.second.scramble()
            entry.second.forEach { protein ->
                protein.first.scramble()
                protein.second.scramble()
            }
            val yolk = entry.yolk
            if (yolk != null) {
                yolk.secret.scramble()
            }
        }
    }
    private fun receiveImportData(password: CharArray) = exchangeFactory.createPasswordExchange().receive(password)
    private fun toShellMap(eggsByNest: Map<Nest, List<PasswordInfo>>) = eggsByNest.entries.associate { (nest, passwordInfos) ->
        nest.slot to passwordInfos.map { passwordInfo -> passwordInfo.first.first.copy() }
    }
    private fun importEggs(eggsByNest: Map<Nest, List<PasswordInfo>>) {
        importEggs(eggsByNest.entries.map { (nest, passwordInfos) -> Triple(nest, nest.slot, passwordInfos) })
    }
    private fun importEggs(imports: List<Triple<Nest, Slot, List<PasswordInfo>>>) {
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
    private fun allNestSlots() = nestService.all(includeDefault = true)
        .filter { it.isPresent }
        .map { it.get().slot }
        .toList()
        .toSet()
}
fun Option<List<Option<Shell>>>.toShellList() = map { list ->
    list.map { it.orElse(emptyShell()) }
}.orElse(List(Slot.entries.size) { emptyShell() })
