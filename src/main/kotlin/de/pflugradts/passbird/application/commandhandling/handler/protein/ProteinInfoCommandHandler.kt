package de.pflugradts.passbird.application.commandhandling.handler.protein
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.capabilities.CanPrintInfo
import de.pflugradts.passbird.application.commandhandling.command.ProteinInfoCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.commandInfoOutputs
class ProteinInfoCommandHandler(
    private val canPrintInfo: CanPrintInfo,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
) : TypedCommandHandler<ProteinInfoCommand>(ProteinInfoCommand::class.java) {
    override fun handleCommand(command: ProteinInfoCommand) {
        with(canPrintInfo) {
            userInterfaceAdapterPort.send(proteinCommandOutputs())
        }
    }

    private fun CanPrintInfo.proteinCommandOutputs() = buildList {
        add(outBold("\nAvailable Protein commands:\n"))
        addAll(primaryProteinCommandOutputs())
        addAll(secondaryProteinCommandOutputs())
        add(out("\n"))
    }

    private fun CanPrintInfo.primaryProteinCommandOutputs() = buildList {
        addAll(
            commandInfoOutputs(
                command = "p?",
                action = "(help)",
                description = "Displays this help menu for Protein commands.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "p[EggId]",
                action = "(info)",
                description = "Displays the Protein Types associated with the specified Egg.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "p*[EggId]",
                action = "(details)",
                description = "Displays both the Protein Types and their Structures for the specified Egg.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "p[0-9][EggId]",
                action = "(copy)",
                description = "Copies the Protein Structure in the specified Slot (0–9) to the clipboard.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
    }

    private fun CanPrintInfo.secondaryProteinCommandOutputs() = buildList {
        addAll(
            commandInfoOutputs(
                command = "p+[EggId]",
                action = "(guided)",
                description = "Guides through creating Proteins for the specified Egg.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "p+[0-9][EggId]",
                action = "(update)",
                description = "Updates the Protein Structure and optionally the Type in the specified Slot.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "p-[0-9][EggId]",
                action = "(discard)",
                description = "Deletes the Protein Structure and Type from the specified Slot.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
    }
}
