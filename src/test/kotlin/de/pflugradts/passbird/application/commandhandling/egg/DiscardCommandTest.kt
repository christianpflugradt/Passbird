package de.pflugradts.passbird.application.commandhandling.egg

import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.createInputHandlerFor
import de.pflugradts.passbird.application.commandhandling.handler.egg.DiscardCommandHandler
import de.pflugradts.passbird.application.configuration.Configuration
import de.pflugradts.passbird.application.configuration.fakeConfiguration
import de.pflugradts.passbird.application.fakeUserInterfaceAdapterPort
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.service.fakePasswordService
import de.pflugradts.passbird.domain.service.password.PasswordService
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import strikt.assertions.isNotEqualTo

@Tag(INTEGRATION)
class DiscardCommandTest {

    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
    private val configuration = mockk<Configuration>()
    private val passwordService = mockk<PasswordService>()
    private val commandExecutionTracker = CommandExecutionTracker()
    private val discardCommandHandler =
        DiscardCommandHandler(
            configuration = configuration,
            passwordService = passwordService,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            commandExecutionTracker = commandExecutionTracker,
        )
    private val inputHandler = createInputHandlerFor(discardCommandHandler, commandExecutionTracker)

    @Test
    fun `should handle discard command`() {
        // given
        val args = "EggId"
        val shell = shellOf("d$args")
        val reference = shell.copy()
        val givenEgg = createEggForTesting(withEggIdShell = shellOf(args))
        fakePasswordService(instance = passwordService, withEggs = listOf(givenEgg))
        fakeConfiguration(instance = configuration)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 1) { passwordService.discardEgg(eq(shellOf(args))) }
        verify(exactly = 0) { passwordService.discardEggPermanently(any()) }
        expectThat(shell) isNotEqualTo reference
    }

    @Test
    fun `should handle force discard command`() {
        // given
        val args = "EggId"
        val shell = shellOf("d!$args")
        val reference = shell.copy()
        val givenEgg = createEggForTesting(withEggIdShell = shellOf(args))
        fakePasswordService(instance = passwordService, withEggs = listOf(givenEgg))
        fakeConfiguration(instance = configuration)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 1) { passwordService.discardEggPermanently(eq(shellOf(args))) }
        verify(exactly = 0) { passwordService.discardEgg(any()) }
        expectThat(shell) isNotEqualTo reference
    }

    @Test
    fun `should handle discard command for non existing egg`() {
        // given
        val args = "EggId"
        val shell = shellOf("d$args")
        val reference = shell.copy()
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        fakeConfiguration(instance = configuration)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 1) {
            passwordService.eggExists(eq(shellOf(args)), any<PasswordService.EggNotExistsAction>())
        }
        verify(exactly = 0) { passwordService.discardEgg(eq(shellOf(args))) }
        expectThat(shell) isNotEqualTo reference
    }

    @Test
    fun `should handle discard command with prompt on removal`() {
        // given
        val args = "EggId"
        val shell = shellOf("d$args")
        val reference = shell.copy()
        val givenEgg = createEggForTesting(withEggIdShell = shellOf(args))
        fakePasswordService(instance = passwordService, withEggs = listOf(givenEgg))
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withReceiveConfirmation = true)
        fakeConfiguration(instance = configuration, withPromptOnRemoval = true)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 1) { passwordService.discardEgg(eq(shellOf(args))) }
        expectThat(shell) isNotEqualTo reference
    }

    @Test
    fun `should handle force discard command with prompt on removal`() {
        // given
        val args = "EggId"
        val shell = shellOf("d!$args")
        val reference = shell.copy()
        val givenEgg = createEggForTesting(withEggIdShell = shellOf(args))
        fakePasswordService(instance = passwordService, withEggs = listOf(givenEgg))
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withReceiveConfirmation = true)
        fakeConfiguration(instance = configuration, withPromptOnRemoval = true)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 1) { passwordService.discardEggPermanently(eq(shellOf(args))) }
        expectThat(shell) isNotEqualTo reference
    }

    // @verifies REQ-0060
    @Test
    fun `should handle discard command with prompt on removal and operation aborted`() {
        // given
        val args = "EggId"
        val shell = shellOf("d$args")
        val reference = shell.copy()
        val givenEgg = createEggForTesting(withEggIdShell = shellOf(args))
        fakePasswordService(instance = passwordService, withEggs = listOf(givenEgg))
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withReceiveConfirmation = false)
        fakeConfiguration(instance = configuration, withPromptOnRemoval = true)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 0) { passwordService.discardEgg(eq(shellOf(args))) }
        verify(exactly = 1) { userInterfaceAdapterPort.send(eq(outputOf(shellOf("Operation aborted.")))) }
        expectThat(shell) isNotEqualTo reference
    }

    // @verifies REQ-0017, REQ-0060
    @Test
    fun `should handle force discard command with prompt on removal and operation aborted`() {
        // given
        val args = "EggId"
        val shell = shellOf("d!$args")
        val reference = shell.copy()
        val givenEgg = createEggForTesting(withEggIdShell = shellOf(args))
        fakePasswordService(instance = passwordService, withEggs = listOf(givenEgg))
        fakeUserInterfaceAdapterPort(instance = userInterfaceAdapterPort, withReceiveConfirmation = false)
        fakeConfiguration(instance = configuration, withPromptOnRemoval = true)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 0) { passwordService.discardEggPermanently(eq(shellOf(args))) }
        verify(exactly = 1) { userInterfaceAdapterPort.send(eq(outputOf(shellOf("Operation aborted.")))) }
        expectThat(shell) isNotEqualTo reference
    }

    @Test
    fun `should not prompt for removal for non existing egg`() {
        // given
        val args = "EggId"
        val shell = shellOf("d$args")
        val reference = shell.copy()
        fakePasswordService(instance = passwordService, withEggs = emptyList())
        fakeConfiguration(instance = configuration, withPromptOnRemoval = true)

        // when
        expectThat(shell) isEqualTo reference
        inputHandler.handleInput(inputOf(shell))

        // then
        verify(exactly = 1) {
            passwordService.eggExists(eq(shellOf(args)), any<PasswordService.EggNotExistsAction>())
        }
        verify(exactly = 0) { userInterfaceAdapterPort.send(any<Output>()) }
        verify(exactly = 0) { userInterfaceAdapterPort.receiveConfirmation(any()) }
        verify(exactly = 0) { passwordService.discardEgg(eq(shellOf(args))) }
        expectThat(shell) isNotEqualTo reference
    }
}
