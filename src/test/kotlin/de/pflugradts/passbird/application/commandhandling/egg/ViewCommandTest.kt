package de.pflugradts.passbird.application.commandhandling.egg

import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.createInputHandlerFor
import de.pflugradts.passbird.application.commandhandling.handler.egg.ViewCommandHandler
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.service.fakePasswordService
import de.pflugradts.passbird.domain.service.password.PasswordService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import strikt.assertions.isNotEqualTo

@Tag(INTEGRATION)
class ViewCommandTest {

    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
    private val passwordService = mockk<PasswordService>()
    private val commandExecutionTracker = CommandExecutionTracker()
    private val viewCommandHandler = ViewCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker)
    private val inputHandler = createInputHandlerFor(viewCommandHandler, commandExecutionTracker)

    // @verifies REQ-0016
    @Test
    fun `should handle view command`() {
        // given
        val eggId = "EggId"
        val password = "Password"
        val command = shellOf("v$eggId")
        val reference = command.copy()
        fakePasswordService(
            instance = passwordService,
            withEggs = listOf(createEggForTesting(withEggIdShell = shellOf(eggId), withPasswordShell = shellOf(password))),
        )
        val outputs = mutableListOf<Output>()
        every { userInterfaceAdapterPort.send(capture(outputs)) } answers {
            outputs.last().shell.takeIf { value -> value.isNotEmpty }?.let { value ->
                expectThat(value.asString()) isEqualTo password
            }
        }

        // when
        expectThat(command) isEqualTo reference
        inputHandler.handleInput(inputOf(command))

        // then
        verify(exactly = 1) { userInterfaceAdapterPort.send(any<Output>()) }
        expectThat(outputs.first { it.shell.isNotEmpty }.shell) isNotEqualTo shellOf(password)
        expectThat(command) isNotEqualTo reference
    }

    @Test
    fun `should handle view command for non existing password`() {
        // given
        val eggId = "EggId"
        val command = shellOf("v$eggId")
        val reference = command.copy()
        fakePasswordService(
            instance = passwordService,
            withEggs = emptyList(),
        )

        // when
        expectThat(command) isEqualTo reference
        inputHandler.handleInput(inputOf(command))

        // then
        verify(exactly = 0) { userInterfaceAdapterPort.send(any<Output>()) }
        expectThat(command) isNotEqualTo reference
    }
}
