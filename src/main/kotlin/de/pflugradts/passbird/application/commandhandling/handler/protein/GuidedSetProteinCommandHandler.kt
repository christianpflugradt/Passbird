package de.pflugradts.passbird.application.commandhandling.handler.protein

import de.pflugradts.kotlinextensions.orNullText
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.SecureInputUnavailableException
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.GuidedSetProteinCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.eventhandling.ProteinEventOutputControl
import de.pflugradts.passbird.domain.model.egg.InvalidProteinTypeException
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.EVENT_HANDLED
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.password.PasswordService
import de.pflugradts.passbird.domain.service.password.PasswordService.EggNotExistsAction.CREATE_ENTRY_NOT_EXISTS_EVENT
import de.pflugradts.passbird.domain.service.password.ProteinEntry

class GuidedSetProteinCommandHandler(
    private val configuration: ReadableConfiguration,
    private val passwordService: PasswordService,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val proteinEventOutputControl: ProteinEventOutputControl,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<GuidedSetProteinCommand>(GuidedSetProteinCommand::class.java) {
    override fun handleCommand(command: GuidedSetProteinCommand) {
        if (passwordService.eggExists(command.argument, CREATE_ENTRY_NOT_EXISTS_EVENT)) {
            runGuidedSet(command)
        } else {
            commandExecutionTracker.markFailure()
            finish(command)
        }
    }

    private fun runGuidedSet(command: GuidedSetProteinCommand) {
        val selection = receiveTemplateSelection()
        if (selection == null) {
            abort(command, "Operation aborted.")
        } else {
            applySelection(command, selection)
        }
    }

    private fun applySelection(command: GuidedSetProteinCommand, selection: Int) {
        val template = if (selection == 0) {
            null
        } else {
            configuration.domain.protein.templates.getOrNull(selection - 1)
        }
        val rejection = when {
            selection != 0 && template == null -> "Specified template does not exist - Operation aborted."
            template != null && template.slots.isEmpty() -> "Specified template is empty - Operation aborted."
            else -> null
        }
        if (rejection != null) {
            abort(command, rejection)
        } else {
            collectAndPersist(command, template)
        }
    }

    private fun collectAndPersist(command: GuidedSetProteinCommand, template: ReadableConfiguration.ProteinTemplate?) {
        val proteinEntries = collectProteinEntries(command, template)
        if (proteinEntries != null) {
            try {
                if (proteinEntries.isEmpty()) {
                    sendNoProteinUpdatesMessage(command.argument)
                } else {
                    persistProteinEntries(command.argument, proteinEntries)
                }
                finish(command)
            } finally {
                proteinEntries.forEach { entry ->
                    entry.typeShell.scramble()
                    entry.structureShell.scramble()
                }
            }
        }
    }

    private fun collectProteinEntries(
        command: GuidedSetProteinCommand,
        template: ReadableConfiguration.ProteinTemplate?,
    ): List<ProteinEntry>? = try {
        if (template == null) {
            collectUntemplatedProteinEntries(command)
        } else {
            collectTemplatedProteinEntries(command, template)
        }
    } catch (_: SecureInputUnavailableException) {
        abort(command, "Operation aborted.")
        null
    }

    private fun receiveTemplateSelection(): Int? {
        userInterfaceAdapterPort.sendLineBreak()
        userInterfaceAdapterPort.send(outputOf(shellOf("Available Protein templates:")))
        userInterfaceAdapterPort.send(outputOf(shellOf("\t0 none")))
        configuration.domain.protein.templates.forEachIndexed { index, template ->
            userInterfaceAdapterPort.send(outputOf(shellOf("\t${index + 1} ${template.name}")))
        }
        val selectionInput = userInterfaceAdapterPort.receive(outputOf(shellOf("Enter template index or just press enter to abort: ")))
        return try {
            if (selectionInput.isEmpty) null else selectionInput.shell.asString().takeIf(::isExactIndex)?.toIntOrNull()
        } finally {
            selectionInput.invalidate()
        }
    }

    private fun sendNoProteinUpdatesMessage(eggIdShell: Shell) {
        userInterfaceAdapterPort.sendLineBreak()
        userInterfaceAdapterPort.send(
            outputOf(shellOf("No Proteins were updated for egg '${eggIdShell.asString()}'."), EVENT_HANDLED),
        )
    }

    private fun persistProteinEntries(eggIdShell: Shell, proteinEntries: List<ProteinEntry>) {
        proteinEventOutputControl.suppress {
            val result = tryCatching { passwordService.putProteins(eggIdShell, proteinEntries) }
            val invalidType = result.exceptionOrNull() as? InvalidProteinTypeException
            when {
                invalidType != null -> {
                    commandExecutionTracker.markAborted()
                    userInterfaceAdapterPort.send(
                        outputOf(shellOf("${invalidType.message.orNullText()} - Operation aborted."), OPERATION_ABORTED),
                    )
                }

                result.failure -> {
                    commandExecutionTracker.markFailure()
                }

                else -> {
                    userInterfaceAdapterPort.sendLineBreak()
                    userInterfaceAdapterPort.send(
                        outputOf(shellOf("Proteins for egg '${eggIdShell.asString()}' successfully updated."), EVENT_HANDLED),
                    )
                }
            }
        }
    }

    private fun collectUntemplatedProteinEntries(command: GuidedSetProteinCommand): List<ProteinEntry> =
        Slot.entries.mapIndexedNotNull { index, slot ->
            printSlotHeader(index, slot)
            collectUntemplatedProteinEntry(command, slot)
        }

    private fun collectUntemplatedProteinEntry(command: GuidedSetProteinCommand, slot: Slot): ProteinEntry? {
        val currentType = currentType(command, slot)
        val currentStructure = currentStructure(command, slot)
        return try {
            val typeInput = receiveUntemplatedTypeInput(currentType)
            if (currentType.isEmpty && typeInput.isEmpty) {
                null
            } else {
                completeUntemplatedProteinEntry(
                    slot = slot,
                    currentType = currentType,
                    currentStructure = currentStructure,
                    typeInput = typeInput,
                )
            }
        } finally {
            currentType.scramble()
            currentStructure.scramble()
        }
    }

    private fun completeUntemplatedProteinEntry(slot: Slot, currentType: Shell, currentStructure: Shell, typeInput: Input): ProteinEntry? {
        val nextType = if (typeInput.isEmpty) currentType.copy() else typeInput.shell.copy()
        return try {
            val structureInput = receiveUntemplatedStructureInput(currentType, typeInput)
            if (currentType.isEmpty && structureInput.isEmpty) {
                null
            } else {
                val nextStructure = if (structureInput.isEmpty) currentStructure.copy() else structureInput.shell.copy()
                ProteinEntry(slot, nextType, nextStructure)
            }
        } finally {
            typeInput.invalidate()
        }
    }

    private fun receiveUntemplatedTypeInput(currentType: Shell): Input {
        val prompt = if (currentType.isEmpty) {
            "Enter Protein Type or just press enter to continue: "
        } else {
            "Enter new Protein Type to replace '${currentType.asString()}' or just press enter to keep it: "
        }
        return userInterfaceAdapterPort.receive(outputOf(shellOf(prompt)))
    }

    private fun receiveUntemplatedStructureInput(currentType: Shell, typeInput: Input): Input {
        val prompt = when {
            currentType.isEmpty -> "Enter Protein Structure or just press enter to continue: "
            typeInput.isEmpty -> "Enter new Protein Structure to replace existing value or just press enter to keep it: "
            else -> "Enter new Protein Structure or just press enter to keep the existing value: "
        }
        return receiveStructureInput(prompt)
    }

    private fun collectTemplatedProteinEntries(
        command: GuidedSetProteinCommand,
        template: ReadableConfiguration.ProteinTemplate,
    ): List<ProteinEntry> = template.slots.toSortedMap().entries.mapIndexedNotNull { entryIndex, (index, configuredType) ->
        val slot = Slot.slotAt(index)
        printSlotHeader(entryIndex, slot, configuredType)
        collectTemplatedProteinEntry(command, slot, configuredType)
    }

    private fun collectTemplatedProteinEntry(command: GuidedSetProteinCommand, slot: Slot, configuredType: String): ProteinEntry? {
        val currentType = currentType(command, slot)
        val currentStructure = currentStructure(command, slot)
        return try {
            val slotOccupied = currentType.isNotEmpty
            val typeMatches = slotOccupied && currentType.asString() == configuredType
            if (slotOccupied) {
                val notice = if (typeMatches) {
                    "Existing Protein Structure at Slot '${slot.index()}' of Egg '${command.argument.asString()}' will be overwritten if you enter a new value."
                } else {
                    "Existing Protein Type and Structure at Slot '${slot.index()}' of Egg '${command.argument.asString()}' will be overwritten if you enter a new value."
                }
                userInterfaceAdapterPort.send(outputOf(shellOf(notice)))
            }
            val prompt = when {
                !slotOccupied -> "Enter Protein Structure: "
                typeMatches -> "Enter Protein Structure or just press enter to keep existing value: "
                else -> "Enter Protein Structure or just press enter to keep existing Type and Structure: "
            }
            val structureInput = receiveStructureInput(prompt)
            try {
                when {
                    !slotOccupied && structureInput.isEmpty -> null
                    slotOccupied && structureInput.isEmpty -> null
                    else -> ProteinEntry(slot, shellOf(configuredType), structureInput.shell.copy())
                }
            } finally {
                structureInput.invalidate()
            }
        } finally {
            currentType.scramble()
            currentStructure.scramble()
        }
    }

    private fun receiveStructureInput(prompt: String): Input {
        val secureInput = secureInputDetermined()
        val output = outputOf(shellOf(prompt))
        return when (secureInput) {
            true -> userInterfaceAdapterPort.receiveSecurely(output)
            false -> userInterfaceAdapterPort.receive(output)
        }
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

    private fun currentType(command: GuidedSetProteinCommand, slot: Slot) =
        passwordService.viewProteinType(command.argument, slot).get().copy()

    private fun currentStructure(command: GuidedSetProteinCommand, slot: Slot) =
        passwordService.viewProteinStructure(command.argument, slot).get().copy()

    private fun abort(command: GuidedSetProteinCommand, message: String) {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf(message), OPERATION_ABORTED))
        finish(command)
    }

    private fun finish(command: GuidedSetProteinCommand) {
        command.invalidateInput()
        userInterfaceAdapterPort.sendLineBreak()
    }

    private fun printSlotHeader(index: Int, slot: Slot, configuredType: String? = null) {
        if (index == 0) {
            userInterfaceAdapterPort.sendLineBreak()
        } else {
            userInterfaceAdapterPort.sendLineBreak()
            userInterfaceAdapterPort.sendLineBreak()
        }
        val text = configuredType?.let { "Slot ${slot.index()} Type '$it'" } ?: "Slot ${slot.index()}"
        userInterfaceAdapterPort.send(outputOf(shellOf(text), HIGHLIGHT))
    }

    private fun isExactIndex(input: String) = input.isNotEmpty() && input.all(Char::isDigit) && (input == "0" || !input.startsWith('0'))
}
