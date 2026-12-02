package de.pflugradts.passbird.application.commandhandling.handler.egg

import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.ViewTrashCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.password.PasswordService
import de.pflugradts.passbird.domain.service.password.RestoreEggResult
import de.pflugradts.passbird.domain.service.password.TrashEggView
import java.util.Locale

class ViewTrashCommandHandler(
    private val configuration: ReadableConfiguration,
    private val nestService: NestService,
    private val passwordService: PasswordService,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<ViewTrashCommand>(ViewTrashCommand::class.java) {
    override fun handleCommand(command: ViewTrashCommand) {
        var again = true
        while (again) {
            again = processTrashRound()
        }
    }

    private fun processTrashRound(): Boolean {
        val trashedEggs = passwordService.viewTrash()
        if (trashedEggs.isEmpty()) {
            userInterfaceAdapterPort.send(outputOf(shellOf("Trash is empty")))
            userInterfaceAdapterPort.sendLineBreak()
            trashedEggs.scrambleEggIds()
            return false
        }
        val input = userInterfaceAdapterPort.receive(outputOf(shellOf(trashText(trashedEggs))))
        val again = !input.shell.isEmpty
        if (again) {
            processSelection(input, trashedEggs)
        } else {
            input.invalidate()
            userInterfaceAdapterPort.sendLineBreak()
        }
        trashedEggs.scrambleEggIds()
        return again
    }

    private fun processSelection(input: Input, trashedEggs: List<TrashEggView>) {
        val index = input.shell.asString().toIntOrNull()
        if (index == null || index !in trashedEggs.indices) {
            abortOperation()
            userInterfaceAdapterPort.sendLineBreak()
            input.invalidate()
        } else {
            restoreSelected(trashedEggs[index].eggId)
            input.invalidate()
            userInterfaceAdapterPort.sendLineBreak()
        }
    }

    private fun restoreSelected(eggId: Shell) {
        if (restoreConfirmed(eggId)) {
            restoreAndReport(eggId)
        } else {
            abortOperation()
        }
    }

    private fun restoreAndReport(eggId: Shell) {
        val restoreResult = passwordService.restoreEgg(eggId)
        if (restoreResult.failure) {
            commandExecutionTracker.markFailure()
        } else {
            when (restoreResult.getOrThrow()) {
                RestoreEggResult.RESTORED -> {}

                RestoreEggResult.RESTORED_TO_DEFAULT -> {
                    userInterfaceAdapterPort.send(
                        outputOf(shellOf("Original Nest no longer exists. Egg will be restored to Default Nest.")),
                    )
                }

                RestoreEggResult.TARGET_CONFLICT -> {
                    commandExecutionTracker.markAborted()
                    userInterfaceAdapterPort.send(
                        outputOf(
                            shellOf("Egg with same EggId already exists in target Nest - Operation aborted."),
                            OPERATION_ABORTED,
                        ),
                    )
                }

                RestoreEggResult.NOT_FOUND -> {
                    commandExecutionTracker.markFailure()
                }
            }
        }
    }

    private fun abortOperation() {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf("Operation aborted."), OPERATION_ABORTED))
    }

    private fun restoreConfirmed(eggId: Shell) = if (configuration.application.password.promptOnRemoval) {
        userInterfaceAdapterPort.receiveConfirmation(
            outputOf(
                shellOf(
                    """
                    Restoring Egg '${eggId.asString()}'.
                    Input 'c' to confirm or anything else to abort.
                    Your input: 
                    """.trimIndent(),
                ),
            ),
        )
    } else {
        true
    }

    private fun trashText(trashedEggs: List<TrashEggView>) = buildString {
        append("Trash")
        appendLine()
        appendLine()
        append(
            "%-${INDEX_COLUMN_WIDTH}s%-${DAYS_COLUMN_WIDTH}s%s".format(
                Locale.ROOT,
                "Index",
                "Days",
                "Nest/EggId",
            ),
        )
        trashedEggs.forEachIndexed { index, egg ->
            appendLine()
            append(
                "%-${INDEX_COLUMN_WIDTH}s%-${DAYS_COLUMN_WIDTH}s%s".format(
                    Locale.ROOT,
                    "[$index]",
                    egg.deletionAgeDays,
                    "${nestName(egg.nestSlot)}/${egg.eggId.asString()}",
                ),
            )
        }
        appendLine()
        appendLine()
        append("Enter index to restore Egg or just press enter to abort: ")
    }

    private fun nestName(slot: Slot) = nestService.atNestSlot(slot).map { it.viewNestId().asString() }.orElse("Default")

    private fun List<TrashEggView>.scrambleEggIds() = forEach { it.eggId.scramble() }

    private companion object {
        const val INDEX_COLUMN_WIDTH = 8
        const val DAYS_COLUMN_WIDTH = 8
    }
}
