package de.pflugradts.passbird.application.exchange

import de.pflugradts.kotlinextensions.TryResult.Companion.success
import de.pflugradts.passbird.application.ExchangeAdapterPort
import de.pflugradts.passbird.application.PasswordInfoMap
import de.pflugradts.passbird.application.fakeExchangeAdapterPort
import de.pflugradts.passbird.application.mainMocked
import de.pflugradts.passbird.domain.model.ddd.DomainEvent
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.event.EggsExported
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.shell.fakeDec
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.slot.Slot.S2
import de.pflugradts.passbird.domain.model.slot.Slot.S3
import de.pflugradts.passbird.domain.model.slot.Slot.S9
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.fakePasswordService
import de.pflugradts.passbird.domain.service.nest.createNestServiceSpyForTesting
import de.pflugradts.passbird.domain.service.password.PasswordService
import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.containsKey
import strikt.assertions.hasSize
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isNotEqualTo
import java.util.function.Supplier

class PasswordImportExportServiceExportTest {

    private val exchangePassword = "exchange password".toCharArray()

    private val exchangeFactory = mockk<ExchangeFactory>()
    private val passwordService = mockk<PasswordService>()
    private val eventRegistry = mockk<EventRegistry>(relaxed = true)
    private val nestService = createNestServiceSpyForTesting()
    private val passbirdHomeUri = "any uri"
    private val importExportServiceSupplier get() =
        Supplier {
            PasswordImportExportService(
                exchangeFactory = exchangeFactory,
                passwordService = passwordService,
                nestService = nestService,
                eventRegistry = eventRegistry,
            )
        }

    @BeforeEach
    fun setup() {
        mainMocked(arrayOf(passbirdHomeUri))
    }

    // @verifies REQ-0093
    @Test
    fun `should export passwords across multiple nests`() {
        // given
        val givenCurrentNestSlot = S2
        val eggs = testData()
        val exchangeAdapterPort = fakeExchangeAdapterPort(forExchangeFactory = exchangeFactory)
        fakePasswordService(instance = passwordService, withEggs = eggs, withNestService = nestService)
        nestService.place(shellOf("n2"), S2)
        nestService.place(shellOf("n9"), S9)
        nestService.moveToNestAt(givenCurrentNestSlot)
        val exportNestSlot = slot<PasswordInfoMap>()
        val eggCountSlot = slot<EggsExported>()
        every { exchangeAdapterPort.send(capture(exportNestSlot), any()) } answers {
            expectThatActualBytePairsMatchExpected(exportNestSlot.captured, eggs)
            success(Unit)
        }

        // when
        importExportServiceSupplier.get().exportEggs(exchangePassword)

        // then
        verify(exactly = 1) { exchangeFactory.createPasswordExchange() }
        verify { exchangeAdapterPort.send(any(), any()) }
        val actual = exportNestSlot.captured
        expectThat(actual) hasSize 3 containsKey DEFAULT.toNest() containsKey S2.toNest() containsKey S9.toNest()
        expectThat(nestService.currentNest().slot) isEqualTo givenCurrentNestSlot
        verify { eventRegistry.register(capture(eggCountSlot)) }
        verify(exactly = 1) { eventRegistry.processEvents() }
        expectThat(eggCountSlot.isCaptured)
        expectThat(eggCountSlot.captured.count) isEqualTo testData().size
    }

    @Test
    fun `should export selected nests only`() {
        // given
        val givenCurrentNestSlot = S2
        val eggs = testData()
        val exchangeAdapterPort = fakeExchangeAdapterPort(forExchangeFactory = exchangeFactory)
        fakePasswordService(instance = passwordService, withEggs = eggs, withNestService = nestService)
        nestService.place(shellOf("n2"), S2)
        nestService.place(shellOf("n9"), S9)
        nestService.moveToNestAt(givenCurrentNestSlot)
        val exportNestSlot = slot<PasswordInfoMap>()
        val eggCountSlot = slot<EggsExported>()

        // when
        importExportServiceSupplier.get().exportEggs(setOf(DEFAULT, S9), exchangePassword)

        // then
        verify { exchangeAdapterPort.send(capture(exportNestSlot), any()) }
        expectThat(exportNestSlot.captured) hasSize 2 containsKey DEFAULT.toNest() containsKey S9.toNest()
        expectThat(exportNestSlot.captured.containsKey(S2.toNest())).isFalse()
        expectThat(nestService.currentNest().slot) isEqualTo givenCurrentNestSlot
        verify { eventRegistry.register(capture(eggCountSlot)) }
        expectThat(eggCountSlot.captured.count) isEqualTo 4
    }

    @Test
    fun `should not export when no slots are selected`() {
        importExportServiceSupplier.get().exportEggs(emptySet(), exchangePassword)

        verify { exchangeFactory wasNot Called }
        verify { passwordService wasNot Called }
        verify(exactly = 0) { eventRegistry.register(any<DomainEvent>()) }
    }

    @Test
    fun `should scramble exported shells after exchange completes`() {
        // given
        val exportedEgg = createEggForTesting(
            withEggIdShell = shellOf("EggId"),
            withPasswordShell = shellOf("Password"),
            withProteins = mapOf(S3 to ShellPair(shellOf("ProteinType"), shellOf("ProteinStructure"))),
        )
        val exchangeAdapterPort = mockk<ExchangeAdapterPort>()
        val exportNestSlot = slot<PasswordInfoMap>()
        every { exchangeAdapterPort.send(capture(exportNestSlot), any()) } returns success(Unit)
        every { exchangeFactory.createPasswordExchange() } returns exchangeAdapterPort
        fakePasswordService(instance = passwordService, withEggs = listOf(exportedEgg), withNestService = nestService)

        // when
        importExportServiceSupplier.get().exportEggs(setOf(DEFAULT), exchangePassword)

        // then
        val exportedPasswordInfo = exportNestSlot.captured.values.single().single()
        expectThat(exportedPasswordInfo.first.first) isNotEqualTo shellOf("EggId")
        expectThat(exportedPasswordInfo.first.second) isNotEqualTo shellOf("Password")
        expectThat(exportedPasswordInfo.second[S3.index()].first) isNotEqualTo shellOf("ProteinType")
        expectThat(exportedPasswordInfo.second[S3.index()].second) isNotEqualTo shellOf("ProteinStructure")
    }

    @Test
    fun `should not register success event if export exchange fails`() {
        // given
        val givenCurrentNestSlot = S2
        val eggs = testData()
        fakeExchangeAdapterPort(
            forExchangeFactory = exchangeFactory,
            withSendFailure = IllegalStateException("export failed"),
        )
        fakePasswordService(instance = passwordService, withEggs = eggs, withNestService = nestService)
        nestService.place(shellOf("n2"), S2)
        nestService.place(shellOf("n9"), S9)
        nestService.moveToNestAt(givenCurrentNestSlot)

        // when
        importExportServiceSupplier.get().exportEggs(exchangePassword)

        // then
        verify(exactly = 1) { exchangeFactory.createPasswordExchange() }
        verify(exactly = 0) { eventRegistry.register(any<DomainEvent>()) }
        verify(exactly = 0) { eventRegistry.processEvents() }
        expectThat(nestService.currentNest().slot) isEqualTo givenCurrentNestSlot
    }

    private fun Slot.toNest() = nestService.atNestSlot(this).get()
}

private fun expectThatActualBytePairsMatchExpected(actual: PasswordInfoMap, expected: List<Egg>) {
    var index = 0
    actual.keys.forEach { nestSlot ->
        actual.getValue(nestSlot).forEach { element ->
            expectThat(element.first.first) isEqualTo expected[index].viewEggId().fakeDec()
            expectThat(element.first.second) isEqualTo expected[index++].viewPassword().fakeDec()
        }
    }
}
