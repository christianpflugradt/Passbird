package de.pflugradts.passbird.application.commandhandling

import de.pflugradts.passbird.application.commandhandling.factory.CommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.DiscardCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.FavoriteCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.ListCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.MemoryCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.NestCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.ProteinCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.SetCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.YolkCommandFactory
import de.pflugradts.passbird.application.commandhandling.handler.CommandHandler

private val commandFactory = CommandFactory(
    discardCommandFactory = DiscardCommandFactory(),
    favoriteCommandFactory = FavoriteCommandFactory(),
    listCommandFactory = ListCommandFactory(),
    memoryCommandFactory = MemoryCommandFactory(),
    nestCommandFactory = NestCommandFactory(),
    proteinCommandFactory = ProteinCommandFactory(),
    setCommandFactory = SetCommandFactory(),
    yolkCommandFactory = YolkCommandFactory(),
)

fun createInputHandlerFor(
    commandBus: CommandBus,
    rememberedCommandMemory: RememberedCommandMemory = RememberedCommandMemory(),
    commandExecutionTracker: CommandExecutionTracker = CommandExecutionTracker(),
): InputHandler = CommandInputHandler(
    commandBus = commandBus,
    commandFactory = commandFactory,
    rememberedCommandMemory = rememberedCommandMemory,
    commandExecutionTracker = commandExecutionTracker,
)
fun createInputHandlerFor(
    commandHandler: CommandHandler,
    commandExecutionTracker: CommandExecutionTracker = CommandExecutionTracker(),
): InputHandler = CommandInputHandler(
    commandBus = CommandHandlerBus(setOf(commandHandler)),
    commandFactory = commandFactory,
    rememberedCommandMemory = RememberedCommandMemory(),
    commandExecutionTracker = commandExecutionTracker,
)
