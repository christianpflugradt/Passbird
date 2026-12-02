package de.pflugradts.passbird.domain.service.password

import de.pflugradts.passbird.application.configuration.Configuration
import de.pflugradts.passbird.application.security.fakeCryptoProvider
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.event.EggNotFound
import de.pflugradts.passbird.domain.model.shell.EncryptedShell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.fakeDec
import de.pflugradts.passbird.domain.model.shell.fakeEnc
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.slot.Slot.S2
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.createNestServiceForTesting
import de.pflugradts.passbird.domain.service.password.encryption.CryptoProvider
import de.pflugradts.passbird.domain.service.password.tree.EggRepository
import de.pflugradts.passbird.domain.service.password.tree.fakeEggRepository
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isNotEqualTo
import strikt.assertions.isTrue

class DiscardPasswordServiceTest {

    private val cryptoProvider = mockk<CryptoProvider>()
    private val eggRepository = mockk<EggRepository>()
    private val eventRegistry = mockk<EventRegistry>(relaxed = true)
    private val nestService = createNestServiceForTesting()
    private val passwordService = DiscardPasswordService(
        cryptoProvider = cryptoProvider,
        eggRepository = eggRepository,
        eventRegistry = eventRegistry,
        memoryUpdateControl = MemoryUpdateControl(),
        trashRetentionDaysSupplier = { Configuration.Trash().retentionDays },
        nestService = nestService,
        currentEpochDaySupplier = { 100 },
    )

    // @verifies REQ-0057
    @Test
    fun `should discard egg`() {
        // given
        val givenEggId = shellOf("EggId")
        val givenPassword = shellOf("Password")
        val givenEgg = createEggForTesting(withEggIdShell = givenEggId, withPasswordShell = givenPassword)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(givenEgg))

        // when
        expectThat(givenEgg.viewPassword().fakeDec()) isEqualTo givenPassword
        passwordService.discardEgg(givenEggId, 100)

        // then
        verify(exactly = 1) { eventRegistry.processEvents() }
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 1) { eggRepository.discardFavorites(givenEgg.associatedNest(), givenEgg.viewEggId()) }
        verify(exactly = 1) { eggRepository.discardMemory(givenEgg.associatedNest(), givenEgg.viewEggId()) }
        expectThat(givenEgg.viewPassword()) isEqualTo givenPassword.fakeEnc()
        expectThat(givenEgg.isTrashed()).isTrue()
    }

    // @verifies REQ-0012
    @Test
    fun `should move egg to trash`() {
        // given
        val givenEggId = shellOf("EggId")
        val givenEgg = createEggForTesting(withEggIdShell = givenEggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(givenEgg))

        // when
        passwordService.discardEgg(givenEggId, 100)

        // then
        expectThat(givenEgg.isTrashed()).isTrue()
        expectThat(givenEgg.deletionEpochDay()) isEqualTo 100
        verify(exactly = 1) { eggRepository.discardMemory(givenEgg.associatedNest(), givenEgg.viewEggId()) }
    }

    @Test
    fun `should not discard anything if there is no match`() {
        // given
        val givenEggId = shellOf("EggId")
        val otherEggId = shellOf("try this")
        val givenEgg = createEggForTesting(withEggIdShell = givenEggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(givenEgg))
        val eggNotFoundSlot = slot<EggNotFound>()

        // when
        passwordService.discardEgg(otherEggId, 100)

        // then
        verify { eventRegistry.register(capture(eggNotFoundSlot)) }
        expectThat(eggNotFoundSlot.isCaptured).isTrue()
        expectThat(eggNotFoundSlot.captured.eggIdShell) isEqualTo otherEggId
        verify(exactly = 1) { eventRegistry.processEvents() }
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 0) { eggRepository.discardFavorites(any(), any()) }
    }

    // @verifies REQ-0020
    @Test
    fun `should discard existing protein`() {
        // given
        val eggId = shellOf("ProteinEgg")
        val type = shellOf("typeA")
        val structure = shellOf("structA")
        val egg = createEggForTesting(withEggIdShell = eggId)
        fakeCryptoProvider(instance = cryptoProvider)
        // add a protein manually using encrypted shells
        val encryptedType: EncryptedShell = cryptoProvider.encrypt(type)
        val encryptedStructure: EncryptedShell = cryptoProvider.encrypt(structure)
        egg.updateProtein(Slot.S1, encryptedType, encryptedStructure)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(egg))
        expectThat(egg.proteins[Slot.S1.index()].isPresent).isTrue()

        // when
        passwordService.discardProtein(eggId, Slot.S1)

        // then
        expectThat(egg.proteins[Slot.S1.index()].isPresent).isNotEqualTo(true) // now empty
        verify(exactly = 1) { eventRegistry.processEvents() }
        verify(exactly = 1) { eggRepository.sync() }
    }

    @Test
    fun `should not register EggNotFound when discarding non-existent protein`() {
        // given
        val eggId = shellOf("ProteinEggNoSlot")
        val egg = createEggForTesting(withEggIdShell = eggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(egg))
        expectThat(egg.proteins[Slot.S2.index()].isPresent).isNotEqualTo(true)

        // when
        passwordService.discardProtein(eggId, Slot.S2)

        // then
        verify(exactly = 0) { eventRegistry.register(any<EggNotFound>()) }
        verify(exactly = 1) { eventRegistry.processEvents() }
        verify(exactly = 1) { eggRepository.sync() }
    }

    @Test
    fun `should register EggNotFound when discarding protein of missing egg`() {
        // given
        val missingEggId = shellOf("MissingEgg")
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository) // empty repository
        val eggNotFoundSlot = slot<EggNotFound>()

        // when
        passwordService.discardProtein(missingEggId, Slot.S3)

        // then
        verify { eventRegistry.register(capture(eggNotFoundSlot)) }
        expectThat(eggNotFoundSlot.isCaptured).isTrue()
        expectThat(eggNotFoundSlot.captured.eggIdShell) isEqualTo missingEggId
        verify(exactly = 1) { eventRegistry.processEvents() }
        verify(exactly = 1) { eggRepository.sync() }
    }

    // @verifies REQ-0012, REQ-0058
    @Test
    fun `should restore trashed egg into original nest and update memory`() {
        // given
        nestService.place(shellOf("work"), S2)
        val givenEggId = shellOf("EggId")
        val trashedEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = S2, withTrashed = true, withDeletionEpochDay = 88)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(trashedEgg))

        // when
        val actual = passwordService.restoreEgg(givenEggId)

        // then
        expectThat(actual.getOrNull()) isEqualTo RestoreEggResult.RESTORED
        expectThat(trashedEgg.isTrashed()).isFalse()
        expectThat(trashedEgg.associatedNest()) isEqualTo S2
        verify(exactly = 1) { eggRepository.updateMemory(trashedEgg, any(), false) }
        verify(exactly = 1) { eggRepository.sync() }
    }

    // @verifies REQ-0058
    @Test
    fun `should restore trashed egg to default nest when original nest no longer exists`() {
        // given
        val givenEggId = shellOf("EggId")
        val trashedEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = S2, withTrashed = true, withDeletionEpochDay = 88)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(trashedEgg))

        // when
        val actual = passwordService.restoreEgg(givenEggId)

        // then
        expectThat(actual.getOrNull()) isEqualTo RestoreEggResult.RESTORED_TO_DEFAULT
        expectThat(trashedEgg.isTrashed()).isFalse()
        expectThat(trashedEgg.associatedNest()) isEqualTo DEFAULT
        verify(exactly = 1) { eggRepository.updateMemory(trashedEgg, any(), false) }
    }

    // @verifies REQ-0012, REQ-0058
    @Test
    fun `should abort restoring trashed egg when target nest already contains same eggId`() {
        // given
        nestService.place(shellOf("work"), S2)
        val givenEggId = shellOf("EggId")
        val trashedEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = S2, withTrashed = true, withDeletionEpochDay = 88)
        val activeConflict = createEggForTesting(withEggIdShell = givenEggId, withSlot = S2)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(trashedEgg, activeConflict))

        // when
        val actual = passwordService.restoreEgg(givenEggId)

        // then
        expectThat(actual.getOrNull()) isEqualTo RestoreEggResult.TARGET_CONFLICT
        expectThat(trashedEgg.isTrashed()).isTrue()
        verify(exactly = 0) { eggRepository.updateMemory(any(), any(), any()) }
        verify(exactly = 0) { eggRepository.sync() }
    }

    // @verifies REQ-0058
    @Test
    fun `should abort restoring to default nest when fallback target already contains same eggId`() {
        // given
        val givenEggId = shellOf("EggId")
        val trashedEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = S2, withTrashed = true, withDeletionEpochDay = 88)
        val activeConflict = createEggForTesting(withEggIdShell = givenEggId, withSlot = DEFAULT)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(trashedEgg, activeConflict))

        // when
        val actual = passwordService.restoreEgg(givenEggId)

        // then
        expectThat(actual.getOrNull()) isEqualTo RestoreEggResult.TARGET_CONFLICT
        expectThat(trashedEgg.associatedNest()) isEqualTo S2
        expectThat(trashedEgg.isTrashed()).isTrue()
    }

    // @verifies REQ-0012
    @Test
    fun `should permanently discard trashed egg from current nest`() {
        // given
        nestService.place(shellOf("work"), S2)
        nestService.moveToNestAt(S2)
        val givenEggId = shellOf("EggId")
        val givenEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = S2, withTrashed = true, withDeletionEpochDay = 100)
        val givenPassword = givenEgg.viewPassword()
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(givenEgg))

        // when
        passwordService.discardEggPermanently(givenEggId)

        // then
        expectThat(givenEgg.viewPassword()) isNotEqualTo givenPassword
        verify(exactly = 1) { eggRepository.discardFavorites(givenEgg.associatedNest(), givenEgg.viewEggId()) }
        verify(exactly = 1) { eggRepository.discardMemory(givenEgg.associatedNest(), givenEgg.viewEggId()) }
    }

    // @verifies REQ-0012, REQ-0063
    @Test
    fun `should clean up trashed eggs older than retention`() {
        // given
        val passwordService = DiscardPasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = MemoryUpdateControl(),
            trashRetentionDaysSupplier = { 15 },
            nestService = nestService,
            currentEpochDaySupplier = { 100 },
        )
        val expiredEgg = createEggForTesting(withEggIdShell = shellOf("expired"), withTrashed = true, withDeletionEpochDay = 80)
        val retainedEgg = createEggForTesting(withEggIdShell = shellOf("retained"), withTrashed = true, withDeletionEpochDay = 90)
        val expiredPassword = expiredEgg.viewPassword()
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(expiredEgg, retainedEgg))

        // when
        val actual = passwordService.cleanupTrash()

        // then
        expectThat(actual.getOrNull()) isEqualTo 1
        expectThat(expiredEgg.viewPassword()) isNotEqualTo expiredPassword
        expectThat(retainedEgg.isTrashed()).isTrue()
        verify(exactly = 1) { eggRepository.sync() }
    }
}
