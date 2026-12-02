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
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.EVENT_HANDLED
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
    private val entryCollector = GuidedProteinEntryCollector(configuration, passwordService, userInterfaceAdapterPort)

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
        entryCollector.collect(command, template)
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

    private fun abort(command: GuidedSetProteinCommand, message: String) {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf(message), OPERATION_ABORTED))
        finish(command)
    }

    private fun finish(command: GuidedSetProteinCommand) {
        command.invalidateInput()
        userInterfaceAdapterPort.sendLineBreak()
    }

    private fun isExactIndex(input: String) = input.isNotEmpty() && input.all(Char::isDigit) && (input == "0" || !input.startsWith('0'))
}
