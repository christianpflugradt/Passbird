package de.pflugradts.passbird.application.boot.main

import de.pflugradts.passbird.application.InactivityTerminationRequestedException
import de.pflugradts.passbird.application.PassbirdRunContext
import de.pflugradts.passbird.application.RunContext
import de.pflugradts.passbird.application.StdinTerminationRequestedException
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.InputHandler
import de.pflugradts.passbird.application.fakeUserInterfaceAdapterPort
import de.pflugradts.passbird.application.process.Initializer
import de.pflugradts.passbird.application.process.inactivity.InactivityHandler
import de.pflugradts.passbird.application.toDirectory
import de.pflugradts.passbird.domain.model.nest.Nest.Companion.DEFAULT
import de.pflugradts.passbird.domain.model.nest.Nest.Companion.createNest
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.model.transfer.fakeInput
import de.pflugradts.passbird.domain.service.nest.createNestServiceSpyForTesting
import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.hasSize
import strikt.assertions.isEqualTo

class PassbirdApplicationTest {

    private val initializer1 = mockk<Initializer>(relaxed = true)
    private val initializer2 = mockk<Initializer>(relaxed = true)
    private val initializer3 = mockk<Initializer>(relaxed = true)
    private val inactivityHandler = mockk<InactivityHandler>(relaxed = true)
    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>()
    private val nestService = createNestServiceSpyForTesting()
    private val inputHandler = mockk<InputHandler>()
    private fun passbirdApplication(runContext: RunContext = PassbirdRunContext("/tmp".toDirectory(), Slot.DEFAULT)) = PassbirdApplication(
        inactivityHandler = inactivityHandler,
        initializers = setOf(initializer1, initializer2, initializer3),
        inputHandler = inputHandler,
        nestService = nestService,
        runContext = runContext,
        userInterfaceAdapterPort = userInterfaceAdapterPort,
    )

    @Test
    fun `should delegate input`() {
        // given
        val input1 = fakeInput("n1")
        val input2 = fakeInput("vtest")
        val input3 = fakeInput("")
        val interrupt = fakeInput(INTERRUPT)
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(input1, input2, input3, interrupt),
        )
        every { inputHandler.handleInput(any()) } returns Unit

        // when
        passbirdApplication().boot()

        // then
        listOf(
            input1,
            input2,
            input3,
        ).forEach { verify(exactly = 1) { inputHandler.handleInput(it) } }
    }

    @Test
    fun `should display nest if current is other than default`() {
        // given
        val input1 = fakeInput("h")
        val interrupt = fakeInput(INTERRUPT)
        val givenNest = createNest(shellOf("mynest"), Slot.S1)
        val expectedNestPrefixSlot = mutableListOf<Output>()
        val expectedPromptPrefixSlot = mutableListOf<Output>()
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(input1, interrupt),
        )
        every { inputHandler.handleInput(any()) } returns Unit
        every { nestService.currentNest() } returns givenNest

        // when
        passbirdApplication().boot()

        // then
        verify { userInterfaceAdapterPort.receive(capture(expectedNestPrefixSlot), capture(expectedPromptPrefixSlot)) }
        expectThat(expectedNestPrefixSlot) hasSize 2
        expectedNestPrefixSlot.forEach { expectThat(it.shell.asString()) isEqualTo "[${givenNest.viewNestId().asString()}] " }
        expectedPromptPrefixSlot.forEach { expectThat(it.shell.asString()) isEqualTo "Enter command: " }
    }

    @Test
    fun `should display no nest if current is default`() {
        // given
        val input1 = fakeInput("h")
        val interrupt = fakeInput(INTERRUPT)
        val expectedNestPrefixSlot = mutableListOf<Output>()
        val expectedPromptPrefixSlot = mutableListOf<Output>()
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(input1, interrupt),
        )
        every { inputHandler.handleInput(any()) } returns Unit
        every { nestService.currentNest() } returns DEFAULT

        // when
        passbirdApplication().boot()

        // then
        verify { userInterfaceAdapterPort.receive(capture(expectedNestPrefixSlot), capture(expectedPromptPrefixSlot)) }
        expectThat(expectedNestPrefixSlot) hasSize 2
        expectedNestPrefixSlot.forEach { expectThat(it.shell.asString()) isEqualTo "" }
        expectedPromptPrefixSlot.forEach { expectThat(it.shell.asString()) isEqualTo "Enter command: " }
    }

    @Test
    fun `should set initial nest`() {
        // given
        val initialNestSlot = "5"
        val interrupt = fakeInput(INTERRUPT)
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(interrupt),
        )
        every { inputHandler.handleInput(any()) } returns Unit

        // when
        nestService.place(shellOf("nest5"), Slot.S5)
        passbirdApplication(PassbirdRunContext("/tmp".toDirectory(), slotAt(initialNestSlot))).boot()

        // then
        verify(exactly = 1) { nestService.moveToNestAt(slotAt(initialNestSlot)) }
        expectThat(nestService.currentNest().slot) isEqualTo slotAt(initialNestSlot)
    }

    @Test
    fun `should run initializers`() {
        // given
        val interrupt = fakeInput(INTERRUPT)
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(interrupt),
        )
        every { inputHandler.handleInput(any()) } returns Unit

        // when
        passbirdApplication().boot()

        // then
        verify(exactly = 1) { initializer1.run() }
        verify(exactly = 1) { initializer2.run() }
        verify(exactly = 1) { initializer3.run() }
    }

    @Test
    fun `should handle inactivity termination while waiting for the next command`() {
        // given
        every { userInterfaceAdapterPort.sendLineBreak() } returns Unit
        every { userInterfaceAdapterPort.receive(any(), any()) } throws InactivityTerminationRequestedException()

        // when
        passbirdApplication().boot()

        // then
        verify(exactly = 1) { inactivityHandler.handlePendingTermination() }
        verify { inputHandler wasNot Called }
    }

    // @verifies REQ-0047
    @Test
    fun `should stop cleanly when stdin terminates while waiting for the next command`() {
        // given
        every { userInterfaceAdapterPort.sendLineBreak() } returns Unit
        every { userInterfaceAdapterPort.receive(any(), any()) } throws StdinTerminationRequestedException()

        // when
        passbirdApplication().boot()

        // then
        verify(exactly = 0) { inactivityHandler.handlePendingTermination() }
        verify { inputHandler wasNot Called }
    }

    @Test
    fun `should handle inactivity termination raised from a nested prompt`() {
        // given
        val input = fakeInput("m1")
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(input),
        )
        every { inputHandler.handleInput(input) } throws InactivityTerminationRequestedException()

        // when
        passbirdApplication().boot()

        // then
        verify(exactly = 1) { inactivityHandler.registerInteraction() }
        verify(exactly = 1) { inactivityHandler.handlePendingTermination() }
    }

    // @verifies REQ-0047
    @Test
    fun `should stop cleanly when stdin termination is raised from a nested prompt`() {
        // given
        val input = fakeInput("m1")
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(input),
        )
        every { inputHandler.handleInput(input) } throws StdinTerminationRequestedException()

        // when
        passbirdApplication().boot()

        // then
        verify(exactly = 1) { inactivityHandler.registerInteraction() }
        verify(exactly = 0) { inactivityHandler.handlePendingTermination() }
    }
}
