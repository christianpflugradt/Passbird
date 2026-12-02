package de.pflugradts.passbird.application.commandhandling.favorite

import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.InputHandler
import de.pflugradts.passbird.application.commandhandling.createInputHandlerFor
import de.pflugradts.passbird.application.commandhandling.handler.favorite.UseFavoriteCommandHandler
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot.S1
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.service.fakePasswordService
import de.pflugradts.passbird.domain.service.password.MemoryUpdateControl
import de.pflugradts.passbird.domain.service.password.PasswordService
import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isFalse
import strikt.assertions.isTrue

@Tag(INTEGRATION)
class UseFavoriteCommandTest {
    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
    private val passwordService = mockk<PasswordService>()
    private val mockedInputHandler = mockk<InputHandler>()
    private val commandExecutionTracker = CommandExecutionTracker()
    private val memoryUpdateControl = spyk(MemoryUpdateControl())
    private val useFavoriteCommandHandler =
        UseFavoriteCommandHandler(
            inputHandler = { mockedInputHandler },
            passwordService = passwordService,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            commandExecutionTracker = commandExecutionTracker,
            memoryUpdateControl = memoryUpdateControl,
            updateOnFavoriteUse = true,
        )
    private val inputHandler = createInputHandlerFor(useFavoriteCommandHandler, commandExecutionTracker)

    // @verifies REQ-0071
    @Test
    fun `should handle use favorite command`() {
        val favoritedEggId = "eggId"
        val forwardCommand = "p0"
        fakePasswordService(instance = passwordService, withFavorites = mapOf(S1 to favoritedEggId))
        every { mockedInputHandler.handleInput(any()) } answers { userInterfaceAdapterPort.sendLineBreak() }

        inputHandler.handleInput(inputOf(shellOf("f1$forwardCommand")))

        verify(exactly = 1) { mockedInputHandler.handleInput(inputOf(shellOf("$forwardCommand$favoritedEggId"))) }
        verify { memoryUpdateControl wasNot Called }
        verify(exactly = 1) { userInterfaceAdapterPort.sendLineBreak() }
    }

    // @verifies REQ-0071
    @Test
    fun `should suppress memory updates during delegated favorite command when configured`() {
        val favoritedEggId = "eggId"
        val forwardCommand = "p0"
        val handler = UseFavoriteCommandHandler(
            inputHandler = { mockedInputHandler },
            passwordService = passwordService,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            commandExecutionTracker = commandExecutionTracker,
            memoryUpdateControl = memoryUpdateControl,
            updateOnFavoriteUse = false,
        )
        val configuredInputHandler = createInputHandlerFor(handler, commandExecutionTracker)
        fakePasswordService(instance = passwordService, withFavorites = mapOf(S1 to favoritedEggId))
        var updatesEnabledWhileForwarding = true
        every { mockedInputHandler.handleInput(any()) } answers {
            updatesEnabledWhileForwarding = memoryUpdateControl.updatesEnabled()
            userInterfaceAdapterPort.sendLineBreak()
        }

        configuredInputHandler.handleInput(inputOf(shellOf("f1$forwardCommand")))

        verify(exactly = 1) { mockedInputHandler.handleInput(inputOf(shellOf("$forwardCommand$favoritedEggId"))) }
        expectThat(updatesEnabledWhileForwarding).isFalse()
        expectThat(memoryUpdateControl.updatesEnabled()).isTrue()
    }

    @Test
    fun `should handle use favorite command on empty favorite slot`() {
        fakePasswordService(instance = passwordService, withFavorites = emptyMap())

        inputHandler.handleInput(inputOf(shellOf("f1p0")))

        verify { mockedInputHandler wasNot Called }
        verify(exactly = 1) { userInterfaceAdapterPort.send(outputOf(shellOf("Favorite entry at slot 1 does not exist."))) }
        verify(exactly = 1) { userInterfaceAdapterPort.sendLineBreak() }
    }
}
