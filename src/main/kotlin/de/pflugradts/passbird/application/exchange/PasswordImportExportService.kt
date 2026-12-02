package de.pflugradts.passbird.application.exchange
import de.pflugradts.kotlinextensions.Option
import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.passbird.application.PasswordInfo
import de.pflugradts.passbird.application.PasswordInfoMap
import de.pflugradts.passbird.application.PasswordYolkInfo
import de.pflugradts.passbird.domain.model.event.EggsExported
import de.pflugradts.passbird.domain.model.nest.Nest
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.emptyShell
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.password.PasswordService
class PasswordImportExportService(
    private val exchangeFactory: ExchangeFactory,
    private val passwordService: PasswordService,
    private val nestService: NestService,
    private val eventRegistry: EventRegistry,
) : ImportExportService {
    private val eggImporter = EggImporter(passwordService, nestService, eventRegistry)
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
                    eggImporter.import(listOf(Triple(nest, targetSlot, passwordInfos)))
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
        eggImporter.import(eggsByNest.entries.map { (nest, passwordInfos) -> Triple(nest, nest.slot, passwordInfos) })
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
