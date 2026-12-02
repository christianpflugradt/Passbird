
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.eventhandling.PassbirdEventRegistry
import de.pflugradts.passbird.application.security.fakeCryptoProvider
import de.pflugradts.passbird.domain.model.egg.EggIdAlreadyExistsException
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.event.EggNotFound
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.service.password.MemoryUpdateControl
import de.pflugradts.passbird.domain.service.password.MovePasswordService
import de.pflugradts.passbird.domain.service.password.encryption.CryptoProvider
import de.pflugradts.passbird.domain.service.password.tree.EggRepository
import de.pflugradts.passbird.domain.service.password.tree.fakeEggRepository
import io.mockk.Called
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isA
import strikt.assertions.isEqualTo
import strikt.assertions.isNotEqualTo
import strikt.assertions.isNotNull
import strikt.assertions.isTrue

internal class MovePasswordServiceTest {

    private val cryptoProvider = mockk<CryptoProvider>()
    private val eggRepository = mockk<EggRepository>()
    private val passbirdEventRegistry = mockk<PassbirdEventRegistry>(relaxed = true)
    private val passwordService = MovePasswordService(
        cryptoProvider,
        eggRepository,
        passbirdEventRegistry,
        MemoryUpdateControl(),
    )

    // @verifies REQ-0057
    @Test
    fun `should move egg`() {
        // given
        val givenEggId = shellOf("EggId123")
        val givenSlot = Slot.S1
        val newSlot = Slot.S2
        val givenEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = givenSlot)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(givenEgg))

        // when
        passwordService.movePassword(givenEggId, newSlot)

        // then
        expectThat(givenEgg.associatedNest()) isEqualTo newSlot isNotEqualTo givenSlot
        verify(exactly = 1) { eggRepository.discardFavorites(givenSlot, givenEgg.viewEggId()) }
        verify(exactly = 1) { eggRepository.discardMemory(givenSlot, givenEgg.viewEggId()) }
        verify(exactly = 1) { passbirdEventRegistry.processEvents() }
    }

    @Test
    fun `should not move egg if it does not exist`() {
        // given
        val givenEggId = shellOf("EggId123")
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository)
        val eggNotFoundSlot = slot<EggNotFound>()

        // when
        passwordService.movePassword(givenEggId, Slot.S1)

        // then
        verify { passbirdEventRegistry.register(capture(eggNotFoundSlot)) }
        expectThat(eggNotFoundSlot.isCaptured).isTrue()
        expectThat(eggNotFoundSlot.captured.eggIdShell) isEqualTo givenEggId
        verify(exactly = 0) { eggRepository.discardFavorites(any(), any()) }
        verify(exactly = 0) { eggRepository.discardMemory(any(), any()) }
        verify(exactly = 1) { passbirdEventRegistry.processEvents() }
    }

    // @verifies REQ-0055
    @Test
    fun `should not move egg if eggId already exists in target nest`() {
        // given
        val givenEggId = shellOf("EggId123")
        val givenSlot = Slot.S1
        val newSlot = Slot.S2
        val givenEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = givenSlot)
        val conflictingEgg = createEggForTesting(withEggIdShell = givenEggId, withSlot = newSlot)
        fakeCryptoProvider(instance = cryptoProvider)
        fakeEggRepository(instance = eggRepository, withEggs = listOf(givenEgg, conflictingEgg))

        // when
        val actual = tryCatching { passwordService.movePassword(givenEggId, newSlot) }

        // then
        expectThat(actual.exceptionOrNull()).isNotNull().isA<EggIdAlreadyExistsException>()
        expectThat(givenEgg.associatedNest()) isEqualTo givenSlot isNotEqualTo newSlot
        verify(exactly = 0) { eggRepository.discardFavorites(any(), any()) }
        verify(exactly = 0) { eggRepository.discardMemory(any(), any()) }
        verify { passbirdEventRegistry wasNot Called }
    }
}
