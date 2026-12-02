package de.pflugradts.passbird.application.commandhandling

import de.pflugradts.passbird.application.commandhandling.factory.CommandFactory
import de.pflugradts.passbird.application.commandhandling.handler.CommandHandler

private val commandFactory = CommandFactory()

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
