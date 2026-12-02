package de.pflugradts.passbird.application.commandhandling.handler.protein
import de.pflugradts.kotlinextensions.orNullText
import de.pflugradts.passbird.application.SecureInputUnavailableException
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.SetProteinCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.domain.model.egg.InvalidProteinTypeException
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.password.PasswordService
import de.pflugradts.passbird.domain.service.password.PasswordService.EggNotExistsAction.CREATE_ENTRY_NOT_EXISTS_EVENT
class SetProteinCommandHandler(
    private val configuration: ReadableConfiguration,
    private val passwordService: PasswordService,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<SetProteinCommand>(SetProteinCommand::class.java) {
    override fun handleCommand(command: SetProteinCommand) {
        if (passwordService.eggExists(command.argument, CREATE_ENTRY_NOT_EXISTS_EVENT)) {
            setProtein(command)
        } else {
            commandExecutionTracker.markFailure()
            finish(command)
        }
    }

    private fun setProtein(command: SetProteinCommand) {
        val confirmed = !passwordService.proteinExists(command.argument, command.slot) || commandConfirmed(command)
        val typeInput = if (confirmed) receiveTypeInput(command) else null
        if (typeInput == null) {
            abort(command)
        } else {
            storeProtein(command, typeInput)
        }
    }

    private fun storeProtein(command: SetProteinCommand, typeInput: Input) {
        val stored = try {
            putStructure(command, typeInput).also { if (!it) abort(command) }
        } finally {
            typeInput.invalidate()
        }
        if (stored) {
            finish(command)
        }
    }

    private fun putStructure(command: SetProteinCommand, typeInput: Input): Boolean {
        val structureInput = receiveStructureInput() ?: return false
        return try {
            val present = !structureInput.isEmpty
            if (present) {
                putProtein(eggIdShell = command.argument, slot = command.slot, typeInput = typeInput, structureInput = structureInput)
            }
            present
        } finally {
            structureInput.invalidate()
        }
    }

    private fun receiveStructureInput(): Input? = try {
        structureInputReceived(secureInputDetermined())
    } catch (_: SecureInputUnavailableException) {
        null
    }

    private fun commandConfirmed(command: SetProteinCommand) = if (configuration.application.password.promptOnRemoval &&
        passwordService.eggExists(command.argument, PasswordService.EggNotExistsAction.DO_NOTHING)
    ) {
        val msg = "Existing Protein at Slot '${command.slot.index()}' of Egg '${command.argument.asString()}' " +
            "will be irrevocably overwritten.\nInput 'c' to confirm or anything else to abort.\nYour input: "
        userInterfaceAdapterPort.receiveConfirmation(Output.outputOf(Shell.shellOf(msg)))
    } else {
        true
    }
    private fun secureInputDetermined(): Boolean {
        val secureInput = configuration.domain.protein.secureProteinStructureInput
        if (configuration.domain.protein.promptForProteinStructureInputToggle) {
            val verb = if (secureInput) "Disable" else "Enable"
            if (userInterfaceAdapterPort.receiveYes(outputOf(shellOf("$verb secure input for next input? Y/n ")))) {
                return !secureInput
            }
        }
        return secureInput
    }
    private fun structureInputReceived(secureInput: Boolean) =
        with(outputOf(shellOf("Enter Protein Structure or just press enter to abort: "))) {
            when (secureInput) {
                true -> userInterfaceAdapterPort.receiveSecurely(this)
                false -> userInterfaceAdapterPort.receive(this)
            }
        }
    private fun receiveTypeInput(command: SetProteinCommand): Input? {
        val currentType = passwordService.viewProteinType(
            command.argument,
            command.slot,
        ).get()
        var selectedInput: Input? = null
        return try {
            val typeMsg = if (currentType.isEmpty) {
                "Enter Protein Type or just press enter to abort: "
            } else {
                "Enter new Protein Type to replace '${currentType.asString()}' or just press enter to keep it: "
            }
            selectedInput =
                userInterfaceAdapterPort.receive(outputOf(shellOf(typeMsg))).let { if (it.isEmpty) inputOf(currentType) else it }
            selectedInput.takeIf { it.isNotEmpty }
        } finally {
            if (selectedInput?.shell !== currentType) {
                currentType.scramble()
            }
        }
    }
    private fun putProtein(eggIdShell: Shell, slot: Slot, typeInput: Input, structureInput: Input) {
        val typeShell = typeInput.shell.copy()
        val structureShell = structureInput.shell.copy()
        try {
            if (passwordService.putProtein(
                    eggIdShell = eggIdShell,
                    slot = slot,
                    typeShell = typeShell,
                    structureShell = structureShell,
                ).failure
            ) {
                commandExecutionTracker.markFailure()
            }
        } catch (ex: InvalidProteinTypeException) {
            commandExecutionTracker.markAborted()
            userInterfaceAdapterPort.send(outputOf(shellOf("${ex.message.orNullText()} - Operation aborted."), OPERATION_ABORTED))
        } finally {
            typeShell.scramble()
            structureShell.scramble()
        }
    }
    private fun abort(command: SetProteinCommand) {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf("Operation aborted."), OPERATION_ABORTED))
        finish(command)
    }
    private fun finish(command: SetProteinCommand) {
        command.invalidateInput()
        userInterfaceAdapterPort.sendLineBreak()
    }
}
