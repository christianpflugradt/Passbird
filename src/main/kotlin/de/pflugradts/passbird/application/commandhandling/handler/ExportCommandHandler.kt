package de.pflugradts.passbird.application.commandhandling.handler
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.capabilities.CanListAvailableNests
import de.pflugradts.passbird.application.commandhandling.command.ExportCommand
import de.pflugradts.passbird.application.exchange.ImportExportService
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.nest.NestService
import java.util.Arrays
class ExportCommandHandler(
    private val canListAvailableNests: CanListAvailableNests,
    private val importExportService: ImportExportService,
    private val nestService: NestService,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val commandExecutionTracker: CommandExecutionTracker,
    private val exportPasswordPrompt: ExportPasswordPrompt,
) : TypedCommandHandler<ExportCommand>(ExportCommand::class.java) {
    override fun handleCommand(command: ExportCommand) {
        val exportPassword = when (val passwordPrompt = exportPasswordPrompt.receive()) {
            PasswordPromptResult.Aborted -> {
                sendAbortMessage()
                userInterfaceAdapterPort.sendLineBreak()
                return
            }

            PasswordPromptResult.Mismatched -> {
                userInterfaceAdapterPort.send(
                    outputOf(shellOf("Export passwords do not match. Operation aborted."), OPERATION_ABORTED),
                )
                userInterfaceAdapterPort.sendLineBreak()
                return
            }

            is PasswordPromptResult.Provided -> {
                passwordPrompt.password
            }
        }
        try {
            val exported = if (command.selective) {
                exportSelectedNests(exportPassword.value)
            } else {
                importExportService.exportEggs(exportPassword.value)
            }
            if (exported) {
                exportPassword.generated?.let { userInterfaceAdapterPort.send(outputOf(shellOf("Your export password: $it"))) }
            }
        } finally {
            Arrays.fill(exportPassword.value, '\u0000')
        }
        userInterfaceAdapterPort.sendLineBreak()
    }
    private fun exportSelectedNests(password: CharArray): Boolean {
        val availableNestSlots = availableNestSlots()
        userInterfaceAdapterPort.send(outputOf(shellOf("\nAvailable Nests:\n"), HIGHLIGHT))
        userInterfaceAdapterPort.send(outputOf(shellOf(canListAvailableNests.getAvailableNests(includeCurrent = true))))
        val selectedNestSlots = receiveSelectedNestSlots(availableNestSlots) ?: return abortExport()
        return importExportService.exportEggs(selectedNestSlots, password)
    }
    private fun availableNestSlots() = nestService.all(includeDefault = true)
        .filter { it.isPresent }
        .map { it.get().slot }
        .toList()
        .toSet()
    private fun receiveSelectedNestSlots(availableNestSlots: Set<Slot>) = userInterfaceAdapterPort.receive(
        outputOf(shellOf("Specify Nest Slots separated by ','.\nYour input: ")),
    ).shell.asString().split(',')
        .map { it.trim() }
        .takeIf { parts -> parts.isNotEmpty() && parts.all { part -> part.length == 1 && part[0].isDigit() } }
        ?.map { part -> slotAt(part) }
        ?.takeIf { selectedSlots -> selectedSlots.distinct().size == selectedSlots.size }
        ?.takeIf { selectedSlots -> selectedSlots.all(availableNestSlots::contains) }
        ?.toSet()
    private fun sendAbortMessage() {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf("Operation aborted."), OPERATION_ABORTED))
    }
    private fun abortExport(): Boolean {
        sendAbortMessage()
        return false
    }
}
