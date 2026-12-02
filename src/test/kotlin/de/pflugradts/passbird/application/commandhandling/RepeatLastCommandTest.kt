package de.pflugradts.passbird.application.commandhandling

import de.pflugradts.kotlinextensions.TryResult.Companion.failure
import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.ClipboardAdapterPort
import de.pflugradts.passbird.application.GlobalHotkeyAdapterPort
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.handler.ListCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.RepeatLastCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.GuidedFlowInteraction
import de.pflugradts.passbird.application.commandhandling.handler.egg.UseCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.UseFlowSteps
import de.pflugradts.passbird.application.commandhandling.handler.egg.ViewCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.UseFavoriteCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.memory.UseMemoryCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.AddNestCommandHandler
import de.pflugradts.passbird.application.configuration.Configuration
import de.pflugradts.passbird.application.configuration.fakeConfiguration
import de.pflugradts.passbird.application.fakeUserInterfaceAdapterPort
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.application.util.fakeSystemOperation
import de.pflugradts.passbird.application.yolk.LiveYolkView
import de.pflugradts.passbird.domain.model.egg.createEggForTesting
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.slot.Slot.S1
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.fakePasswordService
import de.pflugradts.passbird.domain.service.nest.createNestServiceForTesting
import de.pflugradts.passbird.domain.service.password.MemoryUpdateControl
import de.pflugradts.passbird.domain.service.password.PasswordService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.contains
import strikt.assertions.containsExactly
import strikt.assertions.isEqualTo

@Tag(INTEGRATION)
class RepeatLastCommandTest {

    private val userInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
    private val rememberedCommandMemory = RememberedCommandMemory()
    private lateinit var inputHandler: InputHandler

    // @verifies REQ-0052
    @Test
    fun `should report that there is no previous command to repeat`() {
        val commandExecutionTracker = CommandExecutionTracker()
        inputHandler = createInputHandlerFor(
            CommandHandlerBus(
                setOf(
                    RepeatLastCommandHandler(
                        inputHandlerProvider = inputHandlerProvider(),
                        rememberedCommandMemory = rememberedCommandMemory,
                        userInterfaceAdapterPort = userInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                ),
            ),
            rememberedCommandMemory,
            commandExecutionTracker,
        )

        inputHandler.handleInput(inputOf(shellOf(".")))

        verify(exactly = 1) {
            userInterfaceAdapterPort.send(
                outputOf(shellOf("No previous command is available to repeat."), OPERATION_ABORTED),
            )
        }
    }

    // @verifies REQ-0039
    @Test
    fun `should repeat the last valid command despite invalid and repeat inputs`() {
        val passwordService = mockk<PasswordService>()
        val nestService = createNestServiceForTesting()
        val recordingUserInterfaceAdapterPort = RecordingUserInterfaceAdapterPort()
        fakePasswordService(
            instance = passwordService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = shellOf("Miro")),
                createEggForTesting(withEggIdShell = shellOf("Mail")),
                createEggForTesting(withEggIdShell = shellOf("miroBoard")),
            ),
            withNestService = nestService,
        )
        val commandExecutionTracker = CommandExecutionTracker()
        inputHandler = createInputHandlerFor(
            CommandHandlerBus(
                setOf(
                    ListCommandHandler(nestService, passwordService, recordingUserInterfaceAdapterPort),
                    RepeatLastCommandHandler(
                        inputHandlerProvider = inputHandlerProvider(),
                        rememberedCommandMemory = rememberedCommandMemory,
                        userInterfaceAdapterPort = recordingUserInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                ),
            ),
            rememberedCommandMemory,
            commandExecutionTracker,
        )

        inputHandler.handleInput(inputOf(shellOf("lmiro")))
        inputHandler.handleInput(inputOf(shellOf("?")))
        inputHandler.handleInput(inputOf(shellOf("quitting")))
        inputHandler.handleInput(inputOf(shellOf(".")))
        inputHandler.handleInput(inputOf(shellOf(".")))

        expectThat(
            recordingUserInterfaceAdapterPort.sentOutputs.map { outputs ->
                outputs.joinToString(separator = "") { it.shell.asString() }
            },
        ).containsExactly("Miro, miroBoard", "Miro, miroBoard", "Miro, miroBoard")
    }

    // @verifies REQ-0039, REQ-0051
    @Test
    fun `should repeat the original forwarded memory command instead of its expanded form`() {
        val passwordService = mockk<PasswordService>()
        val memory = linkedMapOf(DEFAULT to "email")
        fakePasswordService(
            instance = passwordService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = shellOf("email"), withPasswordShell = shellOf("secret-one")),
                createEggForTesting(withEggIdShell = shellOf("calendar"), withPasswordShell = shellOf("secret-two")),
            ),
            withMemory = memory,
        )
        val outputs = mutableListOf<Output>()
        val renderedSecrets = mutableListOf<String>()
        every { userInterfaceAdapterPort.send(capture(outputs)) } answers {
            renderedSecrets += outputs.last().shell.asString()
        }
        val delegatingInputHandler = DelegatingInputHandler()
        val commandExecutionTracker = CommandExecutionTracker()
        inputHandler = createInputHandlerFor(
            CommandHandlerBus(
                setOf(
                    RepeatLastCommandHandler(
                        inputHandlerProvider = inputHandlerProvider(),
                        rememberedCommandMemory = rememberedCommandMemory,
                        userInterfaceAdapterPort = userInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                    UseMemoryCommandHandler(
                        inputHandler = { delegatingInputHandler },
                        passwordService = passwordService,
                        userInterfaceAdapterPort = userInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                    ViewCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
                ),
            ),
            rememberedCommandMemory,
            commandExecutionTracker,
        )
        delegatingInputHandler.delegate = inputHandler

        inputHandler.handleInput(inputOf(shellOf("m0v")))
        memory[DEFAULT] = "calendar"
        inputHandler.handleInput(inputOf(shellOf(".")))

        verify(exactly = 2) { userInterfaceAdapterPort.send(any<Output>()) }
        expectThat(renderedSecrets).containsExactly("secret-one", "secret-two")
    }

    // @verifies REQ-0051
    @Test
    fun `should resolve the favorite slot again when repeating a favorite command`() {
        val passwordService = mockk<PasswordService>()
        val favorites = linkedMapOf(S1 to "email")
        fakePasswordService(
            instance = passwordService,
            withEggs = listOf(
                createEggForTesting(withEggIdShell = shellOf("email"), withPasswordShell = shellOf("secret-one")),
                createEggForTesting(withEggIdShell = shellOf("calendar"), withPasswordShell = shellOf("secret-two")),
            ),
            withFavorites = favorites,
        )
        val outputs = mutableListOf<Output>()
        val renderedSecrets = mutableListOf<String>()
        every { userInterfaceAdapterPort.send(capture(outputs)) } answers {
            renderedSecrets += outputs.last().shell.asString()
        }
        val delegatingInputHandler = DelegatingInputHandler()
        val commandExecutionTracker = CommandExecutionTracker()
        inputHandler = createInputHandlerFor(
            CommandHandlerBus(
                setOf(
                    RepeatLastCommandHandler(
                        inputHandlerProvider = inputHandlerProvider(),
                        rememberedCommandMemory = rememberedCommandMemory,
                        userInterfaceAdapterPort = userInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                    UseFavoriteCommandHandler(
                        inputHandler = { delegatingInputHandler },
                        passwordService = passwordService,
                        userInterfaceAdapterPort = userInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                        memoryUpdateControl = MemoryUpdateControl(),
                        updateOnFavoriteUse = false,
                    ),
                    ViewCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
                ),
            ),
            rememberedCommandMemory,
            commandExecutionTracker,
        )
        delegatingInputHandler.delegate = inputHandler

        inputHandler.handleInput(inputOf(shellOf("f1v")))
        favorites[S1] = "calendar"
        inputHandler.handleInput(inputOf(shellOf(".")))

        expectThat(renderedSecrets).containsExactly("secret-one", "secret-two")
    }

    // @verifies REQ-0039
    @Test
    fun `should prompt again and complete an aborted command on repeat`() {
        val addNestUserInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
        val addNestRememberedCommandMemory = RememberedCommandMemory()
        val nestService = createNestServiceForTesting()
        lateinit var addNestInputHandler: InputHandler
        fakeUserInterfaceAdapterPort(
            instance = addNestUserInterfaceAdapterPort,
            withTheseInputs = listOf(Input.emptyInput(), inputOf(shellOf("Work"))),
        )
        val commandExecutionTracker = CommandExecutionTracker()
        addNestInputHandler = createInputHandlerFor(
            CommandHandlerBus(
                setOf(
                    AddNestCommandHandler(nestService, addNestUserInterfaceAdapterPort, commandExecutionTracker),
                    RepeatLastCommandHandler(
                        inputHandlerProvider = { addNestInputHandler },
                        rememberedCommandMemory = addNestRememberedCommandMemory,
                        userInterfaceAdapterPort = addNestUserInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                ),
            ),
            addNestRememberedCommandMemory,
            commandExecutionTracker,
        )
        val outputs = mutableListOf<Output>()

        addNestInputHandler.handleInput(inputOf(shellOf("n+1")))
        addNestInputHandler.handleInput(inputOf(shellOf(".")))

        verify(exactly = 1) { addNestUserInterfaceAdapterPort.send(capture(outputs)) }
        expectThat(outputs.map { it.shell.asString() }).contains("Empty input - Operation aborted.")
        expectThat(nestService.atNestSlot(S1).get().viewNestId().asString()) isEqualTo "Work"
    }

    @Test
    fun `should remember an aborted use command and repeat the full flow`() {
        val configuration = mockk<Configuration>()
        val passwordService = mockk<PasswordService>()
        val clipboardAdapterPort = mockk<ClipboardAdapterPort>()
        val globalHotkeyAdapterPort = mockk<GlobalHotkeyAdapterPort>()
        val useUserInterfaceAdapterPort = mockk<UserInterfaceAdapterPort>(relaxed = true)
        val systemOperation = mockk<SystemOperation>()
        val registerInteraction = mockk<() -> Unit>(relaxed = true)
        val rememberedCommandMemory = RememberedCommandMemory()
        val commandExecutionTracker = CommandExecutionTracker()
        fakeConfiguration(instance = configuration, withFlowGlobalHotkeyEnabled = false)
        fakeSystemOperation(instance = systemOperation)
        fakePasswordService(
            instance = passwordService,
            withEggs = listOf(createEggForTesting(withEggIdShell = shellOf("egg"), withProteins = emptyMap())),
        )
        every { clipboardAdapterPort.post(any()) } returns failure(IllegalStateException("clipboard unavailable"))
        every { globalHotkeyAdapterPort.register(any()) } returns null
        val outputs = mutableListOf<Output>()
        every { useUserInterfaceAdapterPort.send(capture(outputs)) } returns Unit
        lateinit var useInputHandler: InputHandler
        useInputHandler = createInputHandlerFor(
            CommandHandlerBus(
                setOf(
                    createUseCommandHandler(
                        configuration = configuration,
                        passwordService = passwordService,
                        clipboardAdapterPort = clipboardAdapterPort,
                        globalHotkeyAdapterPort = globalHotkeyAdapterPort,
                        userInterfaceAdapterPort = useUserInterfaceAdapterPort,
                        registerInteraction = registerInteraction,
                        systemOperation = systemOperation,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                    RepeatLastCommandHandler(
                        inputHandlerProvider = { useInputHandler },
                        rememberedCommandMemory = rememberedCommandMemory,
                        userInterfaceAdapterPort = useUserInterfaceAdapterPort,
                        commandExecutionTracker = commandExecutionTracker,
                    ),
                ),
            ),
            rememberedCommandMemory,
            commandExecutionTracker,
        )

        useInputHandler.handleInput(inputOf(shellOf("uegg")))
        useInputHandler.handleInput(inputOf(shellOf(".")))

        verify(exactly = 2) { clipboardAdapterPort.post(any()) }
        expectThat(outputs.map { it.shell.asString() }).containsExactly(
            "Password could not be copied to clipboard - Operation aborted.",
            "Password could not be copied to clipboard - Operation aborted.",
        )
    }

    private fun inputHandlerProvider() = { inputHandler }

    private fun createUseCommandHandler(
        configuration: Configuration,
        passwordService: PasswordService,
        clipboardAdapterPort: ClipboardAdapterPort,
        globalHotkeyAdapterPort: GlobalHotkeyAdapterPort,
        userInterfaceAdapterPort: UserInterfaceAdapterPort,
        registerInteraction: () -> Unit,
        systemOperation: SystemOperation,
        commandExecutionTracker: CommandExecutionTracker,
    ) = UseCommandHandler(
        useFlowSteps = UseFlowSteps(configuration, passwordService),
        guidedFlowInteraction = GuidedFlowInteraction(
            configuration = configuration,
            globalHotkeyAdapterPort = globalHotkeyAdapterPort,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            registerInteraction = registerInteraction,
        ),
        clipboardAdapterPort = clipboardAdapterPort,
        userInterfaceAdapterPort = userInterfaceAdapterPort,
        liveYolkView = LiveYolkView(
            configuration = configuration,
            clipboardAdapterPort = clipboardAdapterPort,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            systemOperation = systemOperation,
        ),
        commandExecutionTracker = commandExecutionTracker,
    )
}

private class DelegatingInputHandler : InputHandler {
    lateinit var delegate: InputHandler

    override fun handleInput(input: Input) = delegate.handleInput(input)
}

private class RecordingUserInterfaceAdapterPort : UserInterfaceAdapterPort {
    val sentOutputs = mutableListOf<List<Output>>()

    override fun receive(vararg output: Output) = error("not used in RepeatLastCommandTest")
    override fun receiveSecurely(output: Output) = error("not used in RepeatLastCommandTest")
    override fun receiveLineBreakWithin(milliseconds: Long) = error("not used in RepeatLastCommandTest")
    override fun send(vararg output: Output) {
        send(output.asList())
    }
    override fun send(outputs: List<Output>) {
        outputs.takeUnless { all -> all.all { it.shell.isEmpty } }?.let(sentOutputs::add)
    }
    override fun startEphemeralLine(output: Output) = error("not used in RepeatLastCommandTest")
    override fun updateEphemeralLine(output: Output) = error("not used in RepeatLastCommandTest")
    override fun finishEphemeralLine() = error("not used in RepeatLastCommandTest")
    override fun warningSound() = error("not used in RepeatLastCommandTest")
}
