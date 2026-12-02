package de.pflugradts.passbird.application.commandhandling.handler
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.ImportCommand
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.exchange.ImportExportService
import de.pflugradts.passbird.application.exchange.ImportNestPreview
import de.pflugradts.passbird.application.exchange.ShellMap
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.password.PasswordService
import java.util.Arrays
class ImportCommandHandler(
    private val configuration: ReadableConfiguration,
    private val importExportService: ImportExportService,
    private val nestService: NestService,
    private val passwordService: PasswordService,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<ImportCommand>(ImportCommand::class.java) {
    private var selectedNest: SelectedNest? = null
    override fun handleCommand(command: ImportCommand) {
        val password = userInterfaceAdapterPort.receiveSecurely(
            outputOf(shellOf("Input the password for the export file.\nYour input: ")),
        ).shell.toChars()
        try {
            when (if (command.selective) selectiveCommandConfirmed(password) else commandConfirmed(password)) {
                ImportCommandConfirmation.CONFIRMED -> {
                    if (command.selective) {
                        val selectedNest = selectedNest ?: return
                        importExportService.importEggs(selectedNest.slot, selectedNest.targetSlot, password)
                    } else {
                        importExportService.importEggs(password)
                    }
                }

                ImportCommandConfirmation.ABORTED -> {
                    commandExecutionTracker.markAborted()
                    userInterfaceAdapterPort.send(outputOf(shellOf("Operation aborted."), OPERATION_ABORTED))
                }

                ImportCommandConfirmation.FAILED -> {
                    commandExecutionTracker.markFailure()
                }
            }
        } finally {
            Arrays.fill(password, '\u0000')
        }
        userInterfaceAdapterPort.sendLineBreak()
    }
    private fun commandConfirmed(password: CharArray): ImportCommandConfirmation {
        selectedNest = null
        return if (configuration.application.password.promptOnRemoval) {
            confirmOverwrites(password)
        } else {
            ImportCommandConfirmation.CONFIRMED
        }
    }
    private fun confirmOverwrites(password: CharArray): ImportCommandConfirmation {
        val importedEggIds = importExportService.peekImportEggIdShells(password)
        return if (importedEggIds.failure) {
            ImportCommandConfirmation.FAILED
        } else {
            importedEggIds.getOrThrow().useScrambled { importedShells ->
                val overlaps = importedShells.flatMap { (nestSlot, eggIdShells) ->
                    eggIdShells.filter { passwordService.eggExists(it, nestSlot) }.map { Pair(nestSlot, it) }
                }
                if (overlaps.isNotEmpty()) {
                    confirmImport(overlaps)
                } else {
                    ImportCommandConfirmation.CONFIRMED
                }
            }
        }
    }
    private fun selectiveCommandConfirmed(password: CharArray): ImportCommandConfirmation {
        selectedNest = null
        val importedNests = importExportService.peekImportNests(password)
        return if (importedNests.failure) {
            ImportCommandConfirmation.FAILED
        } else {
            importedNests.getOrThrow().takeIf(List<ImportNestPreview>::isNotEmpty)
                ?.useScrambled { importPreviews -> confirmSelectedNest(importPreviews) }
                ?: ImportCommandConfirmation.ABORTED
        }
    }
    private fun confirmSelectedNest(importPreviews: List<ImportNestPreview>): ImportCommandConfirmation {
        userInterfaceAdapterPort.send(outputOf(shellOf("\nAvailable Nests in import file:\n"), HIGHLIGHT))
        userInterfaceAdapterPort.send(
            outputOf(
                shellOf(
                    importPreviews.joinToString("\n") { preview ->
                        labeledValueLine("${preview.slot.index()}:", preview.nestId.asString())
                    },
                ),
            ),
        )
        val sourceSlot = receiveSourceSlot(importPreviews)
        val targetSlot = sourceSlot?.let { receiveTargetSlot() }
        return if (sourceSlot == null || targetSlot == null) {
            ImportCommandConfirmation.ABORTED
        } else {
            confirmSelection(importPreviews.first { it.slot == sourceSlot }, sourceSlot, targetSlot)
        }
    }
    private fun confirmSelection(preview: ImportNestPreview, sourceSlot: Slot, targetSlot: Slot): ImportCommandConfirmation {
        val overwritesDefaultNest = targetSlot == DEFAULT && sourceSlot != DEFAULT
        val replacesOtherNest = nestService.atNestSlot(targetSlot).map { it.viewNestId() != preview.nestId }.orElse(false)
        return if (overwritesDefaultNest || replacesOtherNest) {
            ImportCommandConfirmation.ABORTED
        } else {
            confirmEggOverwrites(preview, sourceSlot, targetSlot)
        }
    }
    private fun confirmEggOverwrites(preview: ImportNestPreview, sourceSlot: Slot, targetSlot: Slot): ImportCommandConfirmation {
        val overlaps = preview.eggIds
            .filter { eggId -> passwordService.eggExists(eggId, targetSlot) }
            .map { eggId -> Pair(targetSlot, eggId) }
        val confirmation = if (overlaps.isNotEmpty()) confirmImport(overlaps) else ImportCommandConfirmation.CONFIRMED
        if (confirmation == ImportCommandConfirmation.CONFIRMED) {
            selectedNest = SelectedNest(sourceSlot, targetSlot)
        }
        return confirmation
    }
    private fun receiveSourceSlot(previews: List<ImportNestPreview>) = receiveNestSlot(
        prompt = "\nSpecify a Nest Slot 0-9 to import or anything else to abort: ",
        availableSlots = previews.map { it.slot }.toSet(),
    )
    private fun receiveTargetSlot() = receiveNestSlot(
        prompt = "Specify a target Nest Slot 0-9 or anything else to abort: ",
        availableSlots = Slot.entries.toSet(),
    )
    private fun receiveNestSlot(prompt: String, availableSlots: Set<Slot>): Slot? {
        val input = userInterfaceAdapterPort.receive(outputOf(shellOf(prompt))).shell.asString()
        return if (input.length == 1 && input[0].isDigit()) slotAt(input).takeIf(availableSlots::contains) else null
    }
    private fun confirmImport(overlaps: List<Pair<Slot, Shell>>) = if (
        userInterfaceAdapterPort.receiveConfirmation(
            outputOf(
                shellOf(
                    listOf(
                        "By importing this file ${overlaps.size} existing Passwords will be irrevocably overwritten.",
                        "The following Eggs will be affected: ${overlaps.joinToString { "${it.second.asString()} (${it.first})" }}",
                        "Input 'c' to confirm or anything else to abort.",
                        "Your input: ",
                    ).joinToString(NEW_LINE),
                ),
            ),
        )
    ) {
        ImportCommandConfirmation.CONFIRMED
    } else {
        ImportCommandConfirmation.ABORTED
    }
}
private enum class ImportCommandConfirmation { CONFIRMED, ABORTED, FAILED }
private data class SelectedNest(val slot: Slot, val targetSlot: Slot)
private fun Shell.toChars() = CharArray(size) { getChar(it) }
private inline fun <T> ShellMap.useScrambled(block: (ShellMap) -> T): T = try {
    block(this)
} finally {
    values.flatten().scrambleShells()
}
private inline fun <T> List<ImportNestPreview>.useScrambled(block: (List<ImportNestPreview>) -> T): T = try {
    block(this)
} finally {
    forEach { preview ->
        preview.nestId.scramble()
        preview.eggIds.scrambleShells()
    }
}
private fun Iterable<Shell>.scrambleShells() = forEach(Shell::scramble)

private val NEW_LINE = '\n'.toString()
