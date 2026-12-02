package de.pflugradts.passbird.application.commandhandling.factory
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.commandhandling.CommandType
import de.pflugradts.passbird.application.commandhandling.CommandVariant
import de.pflugradts.passbird.application.commandhandling.command.ChangeMasterPasswordCommand
import de.pflugradts.passbird.application.commandhandling.command.CustomSetCommand
import de.pflugradts.passbird.application.commandhandling.command.ExportCommand
import de.pflugradts.passbird.application.commandhandling.command.GetCommand
import de.pflugradts.passbird.application.commandhandling.command.HelpCommand
import de.pflugradts.passbird.application.commandhandling.command.ImportCommand
import de.pflugradts.passbird.application.commandhandling.command.NullCommand
import de.pflugradts.passbird.application.commandhandling.command.QuitCommand
import de.pflugradts.passbird.application.commandhandling.command.QuitReason.USER
import de.pflugradts.passbird.application.commandhandling.command.RenameCommand
import de.pflugradts.passbird.application.commandhandling.command.RepeatLastCommand
import de.pflugradts.passbird.application.commandhandling.command.UseCommand
import de.pflugradts.passbird.application.commandhandling.command.ViewCommand
import de.pflugradts.passbird.application.commandhandling.command.base.Command
import de.pflugradts.passbird.application.failure.CommandFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.domain.model.transfer.Input
class CommandFactory(
    private val specialCommandFactories: Map<CommandType, SpecialCommandFactory> = mapOf(
        CommandType.DISCARD to DiscardCommandFactory(),
        CommandType.FAVORITE to FavoriteCommandFactory(),
        CommandType.LIST to ListCommandFactory(),
        CommandType.MEMORY to MemoryCommandFactory(),
        CommandType.NEST to NestCommandFactory(),
        CommandType.PROTEIN to ProteinCommandFactory(),
        CommandType.SET to SetCommandFactory(),
        CommandType.YOLK to YolkCommandFactory(),
    ),
) {
    fun construct(commandType: CommandType, input: Input) = constructDirectly(commandType, input)
        ?: constructWithoutArguments(commandType, input)
        ?: constructViaSpecialFactory(commandType, input)
        ?: NullCommand()
    private fun constructDirectly(commandType: CommandType, input: Input) = when (commandType) {
        CommandType.CUSTOM_SET -> CustomSetCommand(input)

        CommandType.GET -> GetCommand(input)

        CommandType.RENAME -> RenameCommand(input)

        CommandType.USE -> UseCommand(input)

        CommandType.VIEW -> ViewCommand(input)

        CommandType.DISCARD,
        CommandType.EXPORT,
        CommandType.FAVORITE,
        CommandType.HELP,
        CommandType.IMPORT,
        CommandType.KEYSTORE,
        CommandType.LIST,
        CommandType.MEMORY,
        CommandType.NEST,
        CommandType.PROTEIN,
        CommandType.QUIT,
        CommandType.REPEAT,
        CommandType.SET,
        CommandType.YOLK,
        CommandType.UNDEFINED,
        -> null
    }
    private fun constructWithoutArguments(commandType: CommandType, input: Input) = when (commandType) {
        CommandType.EXPORT -> constructWithOptionalStarVariant(input) { ExportCommand(it) }

        CommandType.HELP -> constructWithOptionalStarVariant(input) { HelpCommand(it) }

        CommandType.IMPORT -> constructWithOptionalStarVariant(input) { ImportCommand(it) }

        CommandType.KEYSTORE -> constructSafely(input) { ChangeMasterPasswordCommand() }

        CommandType.QUIT -> constructSafely(input) { QuitCommand(quitReason = USER) }

        CommandType.REPEAT -> constructSafely(input) { RepeatLastCommand() }

        CommandType.CUSTOM_SET,
        CommandType.DISCARD,
        CommandType.FAVORITE,
        CommandType.GET,
        CommandType.LIST,
        CommandType.MEMORY,
        CommandType.NEST,
        CommandType.PROTEIN,
        CommandType.RENAME,
        CommandType.SET,
        CommandType.USE,
        CommandType.VIEW,
        CommandType.YOLK,
        CommandType.UNDEFINED,
        -> null
    }
    private fun constructViaSpecialFactory(commandType: CommandType, input: Input) =
        specialCommandFactories[commandType]?.let { constructSafely(it, input) }
    private fun unsupportedParameterMessage(input: Input) =
        "Parameter for command '${input.command.getChar(0)}' not supported: ${unsupportedParameter(input)}"

    private fun constructSafely(factory: SpecialCommandFactory, input: Input) = tryCatching { factory.constructFromInput(input) }
        .onFailure { reportFailure(CommandFailure(it)) }
        .getOrElse(NullCommand())
    private fun constructSafely(input: Input, supplier: () -> Command) = tryCatching {
        require(input.command.size == 1 && input.data.isEmpty) {
            unsupportedParameterMessage(input)
        }
        supplier()
    }.onFailure { reportFailure(CommandFailure(it)) }
        .getOrElse(NullCommand())
    private fun constructWithOptionalStarVariant(input: Input, supplier: (Boolean) -> Command) = tryCatching {
        require(input.data.isEmpty) {
            unsupportedParameterMessage(input)
        }
        val isShowAllVariant = input.command.size == 2 && input.command.getChar(1) == CommandVariant.SHOW_ALL.value
        require(input.command.size == 1 || isShowAllVariant) {
            unsupportedParameterMessage(input)
        }
        supplier(input.command.size == 2)
    }.onFailure { reportFailure(CommandFailure(it)) }
        .getOrElse(NullCommand())
    private fun unsupportedParameter(input: Input) = buildString {
        append(input.command.slice(1).asString())
        append(input.data.asString())
    }
}
