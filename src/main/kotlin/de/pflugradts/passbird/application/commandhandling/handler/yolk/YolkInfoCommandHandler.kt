package de.pflugradts.passbird.application.commandhandling.handler.yolk

import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.capabilities.CanPrintInfo
import de.pflugradts.passbird.application.commandhandling.command.YolkInfoCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.commandInfoOutputs

class YolkInfoCommandHandler(
    private val canPrintInfo: CanPrintInfo,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
) : TypedCommandHandler<YolkInfoCommand>(YolkInfoCommand::class.java) {
    override fun handleCommand(command: YolkInfoCommand) {
        with(canPrintInfo) {
            userInterfaceAdapterPort.send(
                buildList {
                    add(outBold("\nAvailable Yolk commands:\n"))
                    addAll(
                        commandInfoOutputs(
                            command = "y?",
                            action = "(help)",
                            description = "Displays this help menu for Yolk commands.",
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    addAll(
                        commandInfoOutputs(
                            command = "y[EggId]",
                            action = "(view)",
                            description = "Displays the current TOTP code for the specified Egg.",
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    addAll(
                        commandInfoOutputs(
                            command = "y+[EggId]",
                            action = "(set)",
                            description = "Prompts for a TOTP secret or otpauth URI and stores it for the specified Egg.",
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    addAll(
                        commandInfoOutputs(
                            command = "y-[EggId]",
                            action = "(discard)",
                            description = "Deletes the Yolk stored for the specified Egg.",
                            actionColumnWidth = 13,
                        ).toList(),
                    )
                    add(out("\n"))
                },
            )
        }
    }
}
