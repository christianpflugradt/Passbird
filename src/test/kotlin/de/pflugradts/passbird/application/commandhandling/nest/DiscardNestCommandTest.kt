package de.pflugradts.passbird.application.commandhandling.nest

import de.pflugradts.kotlinextensions.TryResult.Companion.failure
import de.pflugradts.kotlinextensions.TryResult.Companion.success
import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.createInputHandlerFor
import de.pflugradts.passbird.application.commandhandling.handler.nest.DiscardNestCommandHandler
import de.pflugradts.passbird.application.fakeUserInterfaceAdapterPort
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.slot.Slot.S5
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.service.fakePasswordService
import de.pflugradts.passbird.domain.service.nest.createNestServiceForTesting
import de.pflugradts.passbird.domain.service.password.PasswordService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.spyk
import io.mockk.verify
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.hasSize
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isTrue
import java.io.IOException

@Tag(INTEGRATION)
class DiscardNestCommandTest {

    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
    private val nestService = createNestServiceForTesting()
    private val passwordService = mockk<PasswordService>()
    private val commandExecutionTracker = CommandExecutionTracker()
    private val discardNestCommandHandler =
        DiscardNestCommandHandler(
            nestService = nestService,
            passwordService = passwordService,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            commandExecutionTracker = commandExecutionTracker,
        )
    private val inputHandler = createInputHandlerFor(discardNestCommandHandler, commandExecutionTracker)

    @Test
    fun `should handle discard nest command`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("mynest")
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort)
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        nestService.place(givenNest, nestSlotFromInput)

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        verify(exactly = 0) { userInterfaceAdapterPort.send(any<Output>()) }
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
    }

    // @verifies REQ-0067
    @Test
    fun `should abort discard nest if specified nest is default nest`() {
        // given
        val nestSlotIndex = 0
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort)
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        val outputSlot = slot<Output>()

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.captured.shell.asString()) isEqualTo "Default Nest cannot be discarded - Operation aborted."
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isFalse()
    }

    @Test
    fun `should abort discard nest if specified nest does not exist`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort)
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        val outputSlot = slot<Output>()

        // when
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
        inputHandler.handleInput(inputOf(givenInput))

        // then
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.captured.shell.asString()) isEqualTo "Specified Nest does not exist - Operation aborted."
    }

    @Test
    fun `should remain in current nest`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("mynest")
        val currentNestSlot = S5
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort)
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        nestService.place(givenNest, nestSlotFromInput)
        nestService.place(shellOf("current"), currentNestSlot)
        nestService.moveToNestAt(currentNestSlot)

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
        expectThat(nestService.currentNest().slot) isEqualTo currentNestSlot
    }

    @Test
    fun `should move to default nest if current nest is discarded`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("mynest")
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort)
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        nestService.place(givenNest, nestSlotFromInput)
        nestService.moveToNestAt(nestSlotFromInput)

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
        expectThat(nestService.currentNest().slot) isEqualTo DEFAULT
    }

    // @verifies REQ-0070
    @Test
    fun `should move eggs to specified nest if discarded nest is not empty`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("discardnest")
        val targetNest = shellOf("keepnest")
        val targetNestSlot = S5
        val eggId1 = shellOf("EggId1")
        val eggId2 = shellOf("EggId2")
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(inputOf(shellOf("${targetNestSlot.index()}"))),
        )
        fakePasswordService(
            instance = passwordService,
            withNestService = nestService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = eggId1, withSlot = nestSlotFromInput),
                createEggForTesting(withEggIdShell = eggId2, withSlot = nestSlotFromInput),
            ),
        )
        nestService.place(givenNest, nestSlotFromInput)
        nestService.place(targetNest, targetNestSlot)

        // when
        inputHandler.handleInput(inputOf(givenInput))
        nestService.moveToNestAt(targetNestSlot)

        // then
        verify(exactly = 2) { passwordService.moveEgg(any(), targetNestSlot) }
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
    }

    @Test
    fun `should scramble source and target eggId shells after moving eggs out of discarded nest`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val targetNestSlot = S5
        val sourceEggId = spyk(shellOf("SourceEgg"))
        val targetEggId = spyk(shellOf("TargetEgg"))
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(inputOf(shellOf("${targetNestSlot.index()}"))),
        )
        nestService.place(shellOf("discardnest"), nestSlotFromInput)
        nestService.place(shellOf("keepnest"), targetNestSlot)
        every { passwordService.findAllEggIds() } returnsMany listOf(
            listOf(sourceEggId).stream(),
            listOf(targetEggId).stream(),
        )
        every { passwordService.moveEgg(sourceEggId, targetNestSlot) } returns success(Unit)

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        verify(exactly = 1) { passwordService.moveEgg(sourceEggId, targetNestSlot) }
        verify(exactly = 1) { sourceEggId.scramble() }
        verify(exactly = 1) { targetEggId.scramble() }
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isTrue()
    }

    // @verifies REQ-0070
    @Test
    fun `should abort if target nest for eggs to move does not exist`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("discardnest")
        val nonexistentNestSlot = S5
        val eggId1 = shellOf("EggId1")
        val eggId2 = shellOf("EggId2")
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(inputOf(shellOf("${nonexistentNestSlot.index()}"))),
        )
        fakePasswordService(
            instance = passwordService,
            withNestService = nestService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = eggId1, withSlot = nestSlotFromInput),
                createEggForTesting(withEggIdShell = eggId2, withSlot = nestSlotFromInput),
            ),
        )
        nestService.place(givenNest, nestSlotFromInput)
        val outputSlot = slot<Output>()

        // when
        inputHandler.handleInput(inputOf(givenInput))

        // then
        verify(exactly = 0) { passwordService.moveEgg(eggId1, nonexistentNestSlot) }
        verify(exactly = 0) { passwordService.moveEgg(eggId2, nonexistentNestSlot) }
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.captured.shell.asString()) isEqualTo "Nest Slot ${nonexistentNestSlot.index()} is empty - Operation aborted."
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isFalse()
    }

    // @verifies REQ-0070
    @Test
    fun `should abort if target nest contains eggs present in nest to be discarded`() {
        // given
        val nestSlotIndex = 1
        val givenInput = shellOf("n-$nestSlotIndex")
        val nestSlotFromInput = slotAt(nestSlotIndex)
        val givenNest = shellOf("discardnest")
        val targetNest = shellOf("keepnest")
        val targetNestSlot = S5
        val eggId1 = shellOf("EggId1")
        val eggId2 = shellOf("EggId2")
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(inputOf(shellOf("${targetNestSlot.index()}"))),
        )
        fakePasswordService(
            instance = passwordService,
            withNestService = nestService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = eggId1, withSlot = nestSlotFromInput),
                createEggForTesting(withEggIdShell = eggId2, withSlot = nestSlotFromInput),
                createEggForTesting(withEggIdShell = eggId1, withSlot = targetNestSlot),
                createEggForTesting(withEggIdShell = eggId2, withSlot = targetNestSlot),
            ),
        )
        nestService.place(givenNest, nestSlotFromInput)
        nestService.place(targetNest, targetNestSlot)
        val outputSlot = mutableListOf<Output>()

        // when
        inputHandler.handleInput(inputOf(givenInput))
        nestService.moveToNestAt(targetNestSlot)

        // then
        verify(exactly = 0) { passwordService.moveEgg(eggId1, targetNestSlot) }
        verify(exactly = 0) { passwordService.moveEgg(eggId2, targetNestSlot) }
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot) hasSize 2
        expectThat(outputSlot[0].shell.asString()) isEqualTo "The following EggIds exist in both Nests. " +
            "Please move them manually before discarding the Nest: \n- EggId1\n- EggId2"
        expectThat(outputSlot[1].shell.asString()) isEqualTo "Operation aborted."
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isFalse()
    }

    // @verifies REQ-0070
    // @verifies REQ-0098
    @Test
    fun `should report moved eggs and keep nest if moving an egg fails`() {
        // given
        val nestSlotFromInput = slotAt(1)
        val targetNestSlot = S5
        val eggId1 = shellOf("EggId1")
        val eggId2 = shellOf("EggId2")
        val eggId3 = shellOf("EggId3")
        fakeUserInterfaceAdapterPort(
            instance = userInterfaceAdapterPort,
            withTheseInputs = listOf(inputOf(shellOf("${targetNestSlot.index()}"))),
        )
        fakePasswordService(
            instance = passwordService,
            withNestService = nestService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = eggId1, withSlot = nestSlotFromInput),
                createEggForTesting(withEggIdShell = eggId2, withSlot = nestSlotFromInput),
                createEggForTesting(withEggIdShell = eggId3, withSlot = nestSlotFromInput),
            ),
        )
        every { passwordService.moveEgg(any(), targetNestSlot) } returns success(Unit) andThen failure(IOException("disk full"))
        nestService.place(shellOf("discardnest"), nestSlotFromInput)
        nestService.place(shellOf("keepnest"), targetNestSlot)
        val outputSlot = mutableListOf<Output>()

        // when
        inputHandler.handleInput(inputOf(shellOf("n-1")))

        // then
        verify(exactly = 2) { passwordService.moveEgg(any(), targetNestSlot) }
        verify { userInterfaceAdapterPort.send(capture(outputSlot)) }
        expectThat(outputSlot.last().shell.asString()) isEqualTo
            "Moved 1 of 3 Eggs to Nest 'keepnest' before the failure. Nest 'discardnest' was not discarded."
        expectThat(nestService.atNestSlot(nestSlotFromInput).isEmpty).isFalse()
    }
}
