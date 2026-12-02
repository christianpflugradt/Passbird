package de.pflugradts.passbird.domain.service.password
import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.kotlinextensions.TryResult.Companion.success
import de.pflugradts.passbird.domain.model.egg.Egg.Companion.createEgg
import de.pflugradts.passbird.domain.model.egg.requireValidProteinType
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.password.PasswordService.EggNotExistsAction.CREATE_ENTRY_NOT_EXISTS_EVENT
import de.pflugradts.passbird.domain.service.password.encryption.CryptoProvider
import de.pflugradts.passbird.domain.service.password.tree.EggRepository
import java.util.stream.Stream
class PutPasswordService(
    cryptoProvider: CryptoProvider,
    eggRepository: EggRepository,
    eventRegistry: EventRegistry,
    memoryUpdateControl: MemoryUpdateControl,
    private val nestService: NestService,
) : CommonPasswordServiceCapabilities(cryptoProvider, eggRepository, eventRegistry, memoryUpdateControl) {
    fun putEggs(shellPairs: Stream<ShellPair>): TryResult<Unit> {
        shellPairs.forEach { putEgg(it.first, it.second, false) }
        return processEventsAndSync()
    }
    fun putEgg(eggIdShell: Shell, passwordShell: Shell, sync: Boolean = true): TryResult<Unit> {
        challengeEggId(eggIdShell)
        val encryptedPasswordShell = encrypted(passwordShell)
        val nestSlot = nestService.currentNest().slot
        findWithoutUpdatingMemory(eggIdShell).ifPresentOrElse(
            { egg ->
                egg.updatePassword(encryptedPasswordShell)
                updateMemory(egg, sync = false)
            },
            { eggRepository.add(createEgg(nestSlot, encrypted(eggIdShell), encryptedPasswordShell)) },
        )
        return if (sync) processEventsAndSync() else success(Unit)
    }
    fun putProtein(eggIdShell: Shell, slot: Slot, typeShell: Shell, structureShell: Shell): TryResult<Unit> =
        putProtein(eggIdShell = eggIdShell, slot = slot, typeShell = typeShell, structureShell = structureShell, sync = true)

    fun putProteins(eggIdShell: Shell, proteins: List<ProteinEntry>): TryResult<Unit> {
        proteins.forEach { requireValidProteinType(it.typeShell) }
        proteins.forEach {
            putProtein(eggIdShell = eggIdShell, slot = it.slot, typeShell = it.typeShell, structureShell = it.structureShell, sync = false)
        }
        return processEventsAndSync()
    }

    fun putYolk(eggIdShell: Shell, secretShell: Shell, algorithm: String, digits: Int, periodSeconds: Int): TryResult<Unit> {
        if (eggExists(eggIdShell, CREATE_ENTRY_NOT_EXISTS_EVENT)) {
            findWithoutUpdatingMemory(eggIdShell).get().updateYolk(
                secret = encrypted(secretShell),
                algorithm = algorithm,
                digits = digits,
                periodSeconds = periodSeconds,
            )
        }
        return processEventsAndSync()
    }

    private fun putProtein(eggIdShell: Shell, slot: Slot, typeShell: Shell, structureShell: Shell, sync: Boolean): TryResult<Unit> {
        requireValidProteinType(typeShell)
        if (eggExists(eggIdShell, CREATE_ENTRY_NOT_EXISTS_EVENT)) {
            findWithoutUpdatingMemory(eggIdShell).get().updateProtein(slot, encrypted(typeShell), encrypted(structureShell))
        }
        return if (sync) processEventsAndSync() else success(Unit)
    }
}
