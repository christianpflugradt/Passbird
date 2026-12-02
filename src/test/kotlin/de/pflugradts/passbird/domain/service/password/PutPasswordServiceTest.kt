package de.pflugradts.passbird.domain.service.password

import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.security.fakeCryptoProvider
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.egg.InvalidEggIdException
import de.pflugradts.passbird.domain.model.egg.InvalidProteinTypeException
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.emptyShell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.shell.fakeDec
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.createNestServiceForTesting
import de.pflugradts.passbird.domain.service.password.encryption.CryptoProvider
import de.pflugradts.passbird.domain.service.password.tree.EggRepository
import de.pflugradts.passbird.domain.service.password.tree.NestingGround
import de.pflugradts.passbird.domain.service.password.tree.fakeEggRepository
import de.pflugradts.passbird.domain.service.password.tree.fakePasswordTreeAdapterPort
import io.mockk.Called
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isA
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isNotNull
import strikt.assertions.isTrue
import java.io.IOException
import java.util.stream.Stream

class PutPasswordServiceTest {

    private val cryptoProvider = mockk<CryptoProvider>()
    private val eggRepository = mockk<EggRepository>(relaxed = true)
    private val eventRegistry = mockk<EventRegistry>(relaxed = true)
    private val nestService = createNestServiceForTesting()
    private val passwordService = PutPasswordService(
        cryptoProvider = cryptoProvider,
        eggRepository = eggRepository,
        eventRegistry = eventRegistry,
        memoryUpdateControl = MemoryUpdateControl(),
        nestService = nestService,
    )

    @Nested
    inner class ChallengeEggIdTest {
        @Test
        fun `should succeed when challenging alphabetic eggId`() {
            // given
            val givenEggId = shellOf("abcDEF")

            // when
            val actual = tryCatching { passwordService.challengeEggId(givenEggId) }

            // then
            expectThat(actual.success).isTrue()
        }

        @Test
        fun `should succeed when challenging eggId with digit at other than first position`() {
            // given
            val givenEggId = shellOf("abc123")

            // when
            val actual = tryCatching { passwordService.challengeEggId(givenEggId) }

            // then
            expectThat(actual.success).isTrue()
        }

        @Test
        fun `should fail when challenging eggId with digit at first position`() {
            // given
            val givenEggId = shellOf("123abc")

            // when
            val actual = tryCatching { passwordService.challengeEggId(givenEggId) }

            // then
            expectThat(actual.failure).isTrue()
            expectThat(actual.exceptionOrNull()).isNotNull().isA<InvalidEggIdException>()
        }

        @Test
        fun `should fail when challenging eggId with special characters`() {
            // given
            val givenEggId = shellOf("abc!")

            // when
            val actual = tryCatching { passwordService.challengeEggId(givenEggId) }

            // then
            expectThat(actual.failure).isTrue()
            expectThat(actual.exceptionOrNull()).isNotNull().isA<InvalidEggIdException>()
        }

        @Test
        fun `should fail when challenging empty eggId`() {
            // given
            val givenEggId = emptyShell()

            // when
            val actual = tryCatching { passwordService.challengeEggId(givenEggId) }

            // then
            expectThat(actual.failure).isTrue()
            expectThat(actual.exceptionOrNull()).isNotNull().isA<InvalidEggIdException>()
        }
    }

    // @verifies REQ-0011
    @Test
    fun `should insert new egg`() {
        // given
        val existingEggId = shellOf("EggId")
        val newEggId = shellOf("tryThis")
        val newPassword = shellOf("Password")
        val matchingEgg = createEggForTesting(withEggIdShell = existingEggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(matchingEgg))
        val eggSlot = slot<Egg>()

        // when
        passwordService.putEgg(newEggId, newPassword)

        // then
        verify(exactly = 1) { cryptoProvider.encrypt(newEggId) }
        verify(exactly = 1) { cryptoProvider.encrypt(newPassword) }
        verify(exactly = 1) { eggRepository.sync() }
        verify { eggRepository.add(capture(eggSlot)) }
        expectThat(eggSlot.isCaptured).isTrue()
        expectThat(eggSlot.captured.viewEggId().fakeDec()) isEqualTo newEggId
        expectThat(eggSlot.captured.viewPassword().fakeDec()) isEqualTo newPassword
        verify(exactly = 1) { eventRegistry.processEvents() }
    }

    // @verifies REQ-0011
    @Test
    fun `should update existing egg`() {
        // given
        val existingEggId = shellOf("EggId")
        val newPassword = shellOf("Password")
        val matchingEgg = createEggForTesting(withEggIdShell = existingEggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(matchingEgg))

        // when
        passwordService.putEgg(existingEggId, newPassword)

        // then
        verify(exactly = 1) { cryptoProvider.encrypt(newPassword) }
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 1) { eventRegistry.processEvents() }
        expectThat(passwordService.find(eggIdShell = existingEggId).orNull()?.run { viewPassword().fakeDec() }) isEqualTo newPassword
    }

    // @verifies REQ-0010
    @Test
    fun `should return sync failure without processing success events when updating egg persistence fails`() {
        // given
        val existingEggId = shellOf("EggId")
        val newPassword = shellOf("Password")
        val matchingEgg = createEggForTesting(withEggIdShell = existingEggId)
        val originalPassword = matchingEgg.viewPassword().fakeDec()
        val passwordTreeAdapterPort = fakePasswordTreeAdapterPort(
            withEggs = listOf(matchingEgg),
            withSyncFailure = IOException("disk full"),
        )
        val failingEggRepository = NestingGround(
            eggIdMemoryEnabled = false,
            passwordTreeAdapterPort = passwordTreeAdapterPort,
            nestStateView = nestService,
            eventRegistry = eventRegistry,
        )
        val passwordService = PutPasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = failingEggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = MemoryUpdateControl(),
            nestService = nestService,
        )
        fakeCryptoProvider(instance = cryptoProvider)

        // when
        val actual = passwordService.putEgg(existingEggId, newPassword)

        // then
        expectThat(actual.failure).isTrue()
        expectThat(actual.exceptionOrNull()).isNotNull().isA<IOException>()
        verify(exactly = 1) { passwordTreeAdapterPort.sync(any()) }
        verify(exactly = 0) { eventRegistry.processEvents() }
        verify(atLeast = 1) { eventRegistry.clearEvents() }
        expectThat(passwordService.find(eggIdShell = existingEggId).orNull()?.run { viewPassword().fakeDec() }) isEqualTo originalPassword
    }

    // @verifies REQ-0054
    @Test
    fun `should reject invalid eggId`() {
        // given
        val invalidEggId = shellOf("1EggId")

        // when
        val actual = tryCatching { passwordService.putEgg(invalidEggId, shellOf("Password")) }

        // then
        expectThat(actual.failure).isTrue()
        expectThat(actual.exceptionOrNull()).isNotNull().isA<InvalidEggIdException>()
        verify { cryptoProvider wasNot Called }
        verify { eggRepository wasNot Called }
    }

    @Test
    fun `should upsert multiple eggs`() {
        // given
        val newEggId = shellOf("trythis")
        val newPassword = shellOf("dont use this as a password")
        val existingEggId = shellOf("EggId")
        val newPasswordForExistingEggId = shellOf("Password")
        val matchingEgg = createEggForTesting(withEggIdShell = existingEggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(matchingEgg))
        val eggSlot = slot<Egg>()

        // when
        passwordService.putEggs(
            Stream.of(ShellPair(newEggId, newPassword), ShellPair(existingEggId, newPasswordForExistingEggId)),
        )

        // then
        verify(exactly = 1) { cryptoProvider.encrypt(newEggId) }
        verify(exactly = 1) { eggRepository.add(capture(eggSlot)) }
        expectThat(eggSlot.isCaptured).isTrue()
        expectThat(eggSlot.captured.viewEggId().fakeDec()) isEqualTo newEggId
        expectThat(eggSlot.captured.viewPassword().fakeDec()) isEqualTo newPassword
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 1) { eventRegistry.processEvents() }
        expectThat(passwordService.find(eggIdShell = existingEggId).get().viewPassword().fakeDec()) isEqualTo newPasswordForExistingEggId
    }

    @Test
    fun `should accept empty stream`() {
        // given
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository)

        // when
        passwordService.putEggs(Stream.empty())

        // then
        verify(exactly = 0) { eggRepository.add(any()) }
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 1) { eventRegistry.processEvents() }
    }

    // @verifies REQ-0099
    @Test
    fun `should reject invalid protein type`() {
        // given
        val eggId = shellOf("EggWithProtein")
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(createEggForTesting(withEggIdShell = eggId)))

        listOf("", "1type", "type!", "my type").forEach { invalidType ->
            // when
            val actual = tryCatching {
                passwordService.putProtein(
                    eggIdShell = eggId,
                    slot = Slot.S1,
                    typeShell = shellOf(invalidType),
                    structureShell = shellOf("structure"),
                )
            }

            // then
            expectThat(actual.exceptionOrNull()).isNotNull().isA<InvalidProteinTypeException>()
        }
        verify(exactly = 0) { eggRepository.sync() }
    }

    // @verifies REQ-0099
    @Test
    fun `should reject proteins with invalid type before changing any protein`() {
        // given
        val eggId = shellOf("EggWithProtein")
        val egg = createEggForTesting(withEggIdShell = eggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(egg))

        // when
        val actual = tryCatching {
            passwordService.putProteins(
                eggId,
                listOf(
                    ProteinEntry(Slot.S1, shellOf("valid"), shellOf("structure")),
                    ProteinEntry(Slot.S2, shellOf("in valid"), shellOf("structure")),
                ),
            )
        }

        // then
        expectThat(actual.exceptionOrNull()).isNotNull().isA<InvalidProteinTypeException>()
        expectThat(egg.proteins[Slot.S1.index()].isPresent).isFalse()
        verify(exactly = 0) { eggRepository.sync() }
    }

    @Test
    fun `should add protein to existing egg`() {
        // given
        val eggId = shellOf("EggWithProtein")
        val egg = createEggForTesting(withEggIdShell = eggId)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(egg))
        val type = shellOf("typeA")
        val structure = shellOf("structureA")

        // when
        passwordService.putProtein(eggIdShell = eggId, slot = Slot.S1, typeShell = type, structureShell = structure)

        // then
        verify(exactly = 1) { cryptoProvider.encrypt(type) }
        verify(exactly = 1) { cryptoProvider.encrypt(structure) }
        expectThat(egg.proteins[Slot.S1.index()].isPresent).isTrue()
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 1) { eventRegistry.processEvents() }
    }

    @Test
    fun `should upsert multiple proteins and sync once`() {
        val eggId = shellOf("EggWithProtein")
        val egg = createEggForTesting(
            withEggIdShell = eggId,
            withProteins = mapOf(Slot.S1 to ShellPair(shellOf("old"), shellOf("secret"))),
        )
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(egg))

        passwordService.putProteins(
            eggId,
            listOf(
                ProteinEntry(Slot.S1, shellOf("user"), shellOf("alice")),
                ProteinEntry(Slot.S4, shellOf("description"), shellOf("main account")),
            ),
        )

        verify(exactly = 4) { cryptoProvider.encrypt(any()) }
        verify(exactly = 1) { eggRepository.sync() }
        verify(exactly = 1) { eventRegistry.processEvents() }
        expectThat(egg.proteins[Slot.S1.index()].get().viewType().fakeDec()) isEqualTo shellOf("user")
        expectThat(egg.proteins[Slot.S1.index()].get().viewStructure().fakeDec()) isEqualTo shellOf("alice")
        expectThat(egg.proteins[Slot.S4.index()].get().viewType().fakeDec()) isEqualTo shellOf("description")
        expectThat(egg.proteins[Slot.S4.index()].get().viewStructure().fakeDec()) isEqualTo shellOf("main account")
    }

    @Test
    fun `should not add protein when egg does not exist`() {
        // given
        val missingEggId = shellOf("NoEgg")
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository)
        val type = shellOf("typeB")
        val structure = shellOf("structureB")

        // when
        passwordService.putProtein(eggIdShell = missingEggId, slot = Slot.S2, typeShell = type, structureShell = structure)

        // then
        verify(exactly = 0) { cryptoProvider.encrypt(type) }
        verify(exactly = 0) { cryptoProvider.encrypt(structure) }
        verify(exactly = 2) { eventRegistry.processEvents() }
        verify(exactly = 1) { eggRepository.sync() }
    }
}
