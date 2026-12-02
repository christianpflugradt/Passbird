package de.pflugradts.passbird.application.commandhandling.handler.memory
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.capabilities.CanPrintInfo
import de.pflugradts.passbird.application.commandhandling.command.MemoryInfoCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.commandInfoOutputs
class MemoryInfoCommandHandler(
    private val canPrintInfo: CanPrintInfo,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
) : TypedCommandHandler<MemoryInfoCommand>(MemoryInfoCommand::class.java) {
    override fun handleCommand(command: MemoryInfoCommand) {
        with(canPrintInfo) {
            userInterfaceAdapterPort.send(
                buildList {
                    add(outBold("\nAvailable Memory commands:\n"))
                    addAll(
                        commandInfoOutputs(
                            command = "m?",
                            action = "(help)",
                            description = "Displays this help menu for Memory commands.",
                            commandColumnWidth = 15,
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    addAll(
                        commandInfoOutputs(
                            command = "m",
                            action = "(info)",
                            description = "Lists the EggIds currently stored in the EggIdMemory.",
                            commandColumnWidth = 15,
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    addAll(
                        commandInfoOutputs(
                            command = "m[0-9]",
                            action = "(copy)",
                            description = "Copies the EggId from the specified Memory Slot to the clipboard.",
                            commandColumnWidth = 15,
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    addAll(
                        commandInfoOutputs(
                            command = "m[0-9]Command",
                            action = "(use)",
                            description = "Executes the specified command using the EggId from the given Memory Slot.",
                            commandColumnWidth = 15,
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    add(out("\n"))
                },
            )
        }
    }
}
