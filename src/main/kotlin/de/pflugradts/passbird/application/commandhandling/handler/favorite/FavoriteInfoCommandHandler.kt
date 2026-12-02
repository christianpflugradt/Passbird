package de.pflugradts.passbird.application.commandhandling.handler.favorite
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.capabilities.CanPrintInfo
import de.pflugradts.passbird.application.commandhandling.command.FavoriteInfoCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.commandInfoOutputs
class FavoriteInfoCommandHandler(
    private val canPrintInfo: CanPrintInfo,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
) : TypedCommandHandler<FavoriteInfoCommand>(FavoriteInfoCommand::class.java) {
    override fun handleCommand(command: FavoriteInfoCommand) {
        with(canPrintInfo) {
            userInterfaceAdapterPort.send(favoriteCommandOutputs())
        }
    }

    private fun CanPrintInfo.favoriteCommandOutputs() = buildList {
        add(outBold("\nAvailable Favorite commands:\n"))
        addAll(
            commandInfoOutputs(
                command = "f?",
                action = "(help)",
                description = "Displays this help menu for Favorite commands.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "f",
                action = "(info)",
                description = "Lists the favorite EggIds for the current Nest.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "f[0-9]",
                action = "(copy)",
                description = "Copies the EggId from the specified Favorite Slot to the clipboard.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "f[0-9]Command",
                action = "(use)",
                description = "Executes the specified command using the EggId from the given Favorite Slot.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "f+[0-9][EggId]",
                action = "(assign)",
                description = "Assigns the specified EggId to the given Favorite Slot.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        addAll(
            commandInfoOutputs(
                command = "f-[0-9]",
                action = null,
                description = "Clears the specified Favorite Slot.",
                commandColumnWidth = 15,
                actionColumnWidth = 13,
            ),
        )
        add(out("\n"))
    }
}
