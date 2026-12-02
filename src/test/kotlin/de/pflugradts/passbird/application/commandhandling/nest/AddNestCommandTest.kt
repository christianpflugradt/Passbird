package de.pflugradts.passbird.application.commandhandling.nest

import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.createInputHandlerFor
import de.pflugradts.passbird.application.commandhandling.handler.nest.AddNestCommandHandler
import de.pflugradts.passbird.application.fakeUserInterfaceAdapterPort
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.emptyShell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.nest.createNestServiceForTesting
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.contains
import strikt.assertions.isEqualTo
import strikt.assertions.isNotEqualTo
import strikt.assertions.isTrue

@Tag(INTEGRATION)
class AddNestCommandTest {

    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
    private val nestService = createNestServiceForTesting()
    private val commandExecutionTracker = CommandExecutionTracker()
    private val addNestCommandHandler = AddNestCommandHandler(nestService, userInterfaceAdapterPort, commandExecutionTracker)
    private val inputHandler = createInputHandlerFor(addNestCommandHandler, commandExecutionTracker)

    // @verifies REQ-0066
    @Test
    fun `should handle add nest command`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n+$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val referenceNest = shellOf("mynest")
        val givenNest = shellOf("mynest")
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withTheseInputs = listOf(inputOf(givenNest)))

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        verify(exactly = 0) { userInterfaceAdapterPort.send(any<Output>()) }
        expectThat(nestService.nestShellAtSlot(nestSlotFromInput)) isEqualTo referenceNest
        expectThat(givenNest) isNotEqualTo referenceNest
    }

    // @verifies REQ-0066
    @Test
    fun `should update existing nest`() {
        // given
        val nestSlotIndex = 1
        val input = inputOf(shellOf("n+$nestSlotIndex"))
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val referenceNest = shellOf("mynest")
        val givenNest = shellOf("mynest")
        val otherNest = shellOf("othernest")
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withTheseInputs = listOf(inputOf(givenNest)))
        nestService.place(otherNest, nestSlotFromInput)
        expectThat(nestService.nestShellAtSlot(nestSlotFromInput)) isEqualTo otherNest

        // when
        inputHandler.handleInput(input)

        // then
        verify(exactly = 0) { userInterfaceAdapterPort.send(any<Output>()) }
        expectThat(nestService.nestShellAtSlot(nestSlotFromInput)) isEqualTo referenceNest
        expectThat(givenNest) isNotEqualTo referenceNest
    }

    @Test
    fun `should handle empty input`() {
        // given
        val nestSlotIndex = 1
        val input = inputOf(shellOf("n+$nestSlotIndex"))
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("")
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withTheseInputs = listOf(inputOf(givenNest)))
        val outputSlot = slot<Output>()

        // when
        inputHandler.handleInput(input)

        // then
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.captured.shell.asString()) contains "Empty input"
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
    }

    // @verifies REQ-0099
    @Test
    fun `should abort for invalid nest name`() {
        // given
        val nestSlotFromInput = slotAt(1)
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withTheseInputs = listOf(inputOf(shellOf("my nest"))))
        val outputSlot = slot<Output>()

        // when
        inputHandler.handleInput(inputOf(shellOf("n+1")))

        // then
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.captured.shell.asString()) isEqualTo
            "Nest name must start with a letter and contain only letters and digits - Operation aborted."
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
    }

    // @verifies REQ-0067
    @Test
    fun `should handle add nest command for default nestSlot`() {
        // given
        val nestSlotIndex = 0
        val input = inputOf(shellOf("n+$nestSlotIndex"))
        val outputSlot = slot<Output>()

        // when
        inputHandler.handleInput(input)

        // then
        verify(exactly = 0) { userInterfaceAdapterPort.receive(any()) }
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.captured.shell.asString()) contains "Default Nest cannot be replaced"
    }

    private fun NestService.nestShellAtSlot(slot: Slot) = atNestSlot(slot).orNull()?.viewNestId() ?: emptyShell()
}
