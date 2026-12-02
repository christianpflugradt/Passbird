package de.pflugradts.passbird.application.commandhandling.handler

import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.capabilities.CanListAvailableNests
import de.pflugradts.passbird.application.commandhandling.createInputHandlerFor
import de.pflugradts.passbird.application.configuration.Configuration
import de.pflugradts.passbird.application.exchange.ImportExportService
import de.pflugradts.passbird.application.fakeUserInterfaceAdapterPort
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.slot.Slot.S2
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.service.nest.createNestServiceForTesting
import de.pflugradts.passbird.domain.service.password.provider.PasswordProvider
import de.pflugradts.passbird.domain.service.password.provider.fakePasswordProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo

class ExportCommandHandlerTest {
    private val exchange = mockk<ImportExportService>()
    private val userInterface = mockk<UserInterfaceAdapterPort>()
    private val nestService = createNestServiceForTesting()
    private val passwordProvider = mockk<PasswordProvider>()
    private val handler = ExportCommandHandler(
        canListAvailableNests = CanListAvailableNests(nestService),
        importExportService = exchange,
        nestService = nestService,
        userInterfaceAdapterPort = userInterface,
        commandExecutionTracker = CommandExecutionTracker(),
        exportPasswordPrompt = ExportPasswordPrompt(Configuration(), passwordProvider, userInterface),
    )
    private val inputHandler = createInputHandlerFor(handler, CommandExecutionTracker())

    // @verifies REQ-0028
    @Test
    fun exportsWithGeneratedPassword() {
        fakeUserInterfaceAdapterPort(userInterface, withTheseInputs = listOf(inputOf(shellOf("y"))))
        fakePasswordProvider(passwordProvider, shellOf("generated"))
        var capturedPassword = charArrayOf()
        every { exchange.exportEggs(any<CharArray>()) } answers {
            capturedPassword = firstArg<CharArray>().copyOf()
            true
        }

        inputHandler.handleInput(inputOf(shellOf("e")))

        expectThat(capturedPassword.concatToString()) isEqualTo "generated"
        verify { userInterface.send(match<Output> { it.shell.asString() == "Your export password: generated" }) }
    }

    @Test
    fun abortsWhenManualPasswordIsEmpty() {
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf("n"))),
            withTheseSecureInputs = listOf(inputOf(shellOf(""))),
        )

        inputHandler.handleInput(inputOf(shellOf("e")))

        verify(exactly = 0) { exchange.exportEggs(any<CharArray>()) }
        verify(exactly = 1) { userInterface.receiveSecurely(any()) }
        verify { userInterface.send(match<Output> { it.shell.asString() == "Operation aborted." }) }
    }

    // @verifies REQ-0028
    @Test
    fun reportsManualPasswordMismatchWithoutExporting() {
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf("n"))),
            withTheseSecureInputs = listOf(inputOf(shellOf("first")), inputOf(shellOf("second"))),
        )

        inputHandler.handleInput(inputOf(shellOf("e")))

        verify(exactly = 0) { exchange.exportEggs(any<CharArray>()) }
        verify { userInterface.send(match<Output> { it.shell.asString() == "Export passwords do not match. Operation aborted." }) }
    }

    // @verifies REQ-0028
    @Test
    fun exportsWithMatchingManualPasswordWithoutDisplayingIt() {
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf("n"))),
            withTheseSecureInputs = listOf(inputOf(shellOf("manual")), inputOf(shellOf("manual"))),
        )
        var capturedPassword = charArrayOf()
        every { exchange.exportEggs(any<CharArray>()) } answers {
            capturedPassword = firstArg<CharArray>().copyOf()
            true
        }

        inputHandler.handleInput(inputOf(shellOf("e")))

        expectThat(capturedPassword.concatToString()) isEqualTo "manual"
        verify(exactly = 0) { userInterface.send(match<Output> { it.shell.asString().startsWith("Your export password:") }) }
    }

    @Test
    fun doesNotDisplayGeneratedPasswordWhenExportFails() {
        fakeUserInterfaceAdapterPort(userInterface, withTheseInputs = listOf(inputOf(shellOf("y"))))
        fakePasswordProvider(passwordProvider, shellOf("generated"))
        every { exchange.exportEggs(any<CharArray>()) } returns false

        inputHandler.handleInput(inputOf(shellOf("e")))

        verify(exactly = 0) { userInterface.send(match<Output> { it.shell.asString().startsWith("Your export password:") }) }
    }

    @Test
    fun usesManualPasswordForAnInvalidPasswordChoice() {
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf("invalid"))),
            withTheseSecureInputs = listOf(inputOf(shellOf("manual")), inputOf(shellOf("manual"))),
        )
        var capturedPassword = charArrayOf()
        every { exchange.exportEggs(any<CharArray>()) } answers {
            capturedPassword = firstArg<CharArray>().copyOf()
            true
        }

        inputHandler.handleInput(inputOf(shellOf("e")))

        expectThat(capturedPassword.concatToString()) isEqualTo "manual"
    }

    // @verifies REQ-0028
    @Test
    fun usesManualPasswordForAnEmptyPasswordChoice() {
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf(""))),
            withTheseSecureInputs = listOf(inputOf(shellOf("manual")), inputOf(shellOf("manual"))),
        )
        var capturedPassword = charArrayOf()
        every { exchange.exportEggs(any<CharArray>()) } answers {
            capturedPassword = firstArg<CharArray>().copyOf()
            true
        }

        inputHandler.handleInput(inputOf(shellOf("e")))

        expectThat(capturedPassword.concatToString()) isEqualTo "manual"
    }

    @Test
    fun abortsSelectiveExportWithANonNumericSelection() {
        assertSelectiveExportIsRejected("x")
    }

    @Test
    fun abortsSelectiveExportWithAnEmptySelection() {
        assertSelectiveExportIsRejected("")
    }

    @Test
    fun abortsSelectiveExportWithAMultiCharacterSlot() {
        assertSelectiveExportIsRejected("10")
    }

    @Test
    fun abortsSelectiveExportWithDuplicateSlots() {
        assertSelectiveExportIsRejected("0,0")
    }

    @Test
    fun abortsSelectiveExportWithAnUnavailableSlot() {
        assertSelectiveExportIsRejected("2")
    }

    // @verifies REQ-0030
    @Test
    fun exportsExactlyTheSelectedNestsWithoutAskingForASelectionMode() {
        nestService.place(shellOf("work"), S2)
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf("y")), inputOf(shellOf("0,2"))),
        )
        fakePasswordProvider(passwordProvider, shellOf("generated"))
        every { exchange.exportEggs(any<Set<Slot>>(), any<CharArray>()) } returns true

        inputHandler.handleInput(inputOf(shellOf("e*")))

        verify { exchange.exportEggs(setOf(DEFAULT, S2), any<CharArray>()) }
        verify { userInterface.receive(match { it.shell.asString() == "Specify Nest Slots separated by ','.\nYour input: " }) }
        verify(exactly = 0) {
            userInterface.receive(
                match { argument ->
                    argument.shell.asString() ==
                        "\nInput 1 to export only selected Nests or 2 to export all Nests except selected Nests.\nYour input: "
                },
            )
        }
    }

    private fun assertSelectiveExportIsRejected(selection: String) {
        fakeUserInterfaceAdapterPort(
            userInterface,
            withTheseInputs = listOf(inputOf(shellOf("y")), inputOf(shellOf(selection))),
        )
        fakePasswordProvider(passwordProvider, shellOf("generated"))

        inputHandler.handleInput(inputOf(shellOf("e*")))

        verify(exactly = 0) { exchange.exportEggs(any<Set<Slot>>(), any<CharArray>()) }
        verify { userInterface.send(match<Output> { it.shell.asString() == "Operation aborted." }) }
    }
}
