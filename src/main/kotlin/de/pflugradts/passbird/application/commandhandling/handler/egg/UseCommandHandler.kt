package de.pflugradts.passbird.application.commandhandling.handler.egg

import de.pflugradts.passbird.application.ClipboardAdapterPort
import de.pflugradts.passbird.application.RegisteredGlobalHotkey
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.UseCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.GuidedFlowInteraction.Companion.WAIT_FOREVER_MILLISECONDS
import de.pflugradts.passbird.application.commandhandling.handler.egg.UseFlowSteps.Step
import de.pflugradts.passbird.application.useScrambled
import de.pflugradts.passbird.application.yolk.LiveYolkView
import de.pflugradts.passbird.application.yolk.YolkClipboardException
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.DEFAULT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.service.password.YolkView

class UseCommandHandler(
    private val useFlowSteps: UseFlowSteps,
    private val guidedFlowInteraction: GuidedFlowInteraction,
    private val clipboardAdapterPort: ClipboardAdapterPort,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val liveYolkView: LiveYolkView,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<UseCommand>(UseCommand::class.java) {

    override fun handleCommand(command: UseCommand) {
        try {
            useFlowSteps.forEgg(command.argument)?.let(::runFlow)
        } finally {
            finish(command)
        }
    }

    private fun runFlow(steps: List<Step>) {
        if (steps.isEmpty()) {
            abort("Guided flow could not be continued")
        } else {
            runSteps(steps)
        }
    }

    private fun runSteps(steps: List<Step>) {
        val registeredHotkey = guidedFlowInteraction.registerHotkeyIfNeeded(steps.size)
        try {
            guidedFlowInteraction.renderInstruction(steps.size, registeredHotkey != null)
            executeAll(steps, registeredHotkey)
        } catch (_: Exception) {
            abort("Guided flow could not be completed")
        } finally {
            runCatching { registeredHotkey?.release() }
        }
    }

    private fun executeAll(steps: List<Step>, registeredHotkey: RegisteredGlobalHotkey?) {
        for ((index, step) in steps.withIndex()) {
            val hasMoreSteps = index < steps.lastIndex
            if (!execute(step, registeredHotkey, hasMoreSteps)) {
                break
            }
            if (step is Step.Yolk || hasMoreSteps) {
                userInterfaceAdapterPort.sendLineBreak()
            }
        }
    }

    private fun execute(step: Step, registeredHotkey: RegisteredGlobalHotkey?, hasMoreSteps: Boolean): Boolean = when (step) {
        is Step.Copy -> copy(step, registeredHotkey, hasMoreSteps)
        is Step.Yolk -> showYolk(step.yolkView, registeredHotkey)
    }

    private fun copy(step: Step.Copy, registeredHotkey: RegisteredGlobalHotkey?, hasMoreSteps: Boolean): Boolean =
        copyToClipboard(step) && (!hasMoreSteps || guidedFlowInteraction.awaitNextAction(registeredHotkey, WAIT_FOREVER_MILLISECONDS))

    private fun copyToClipboard(step: Step.Copy): Boolean {
        var copied = false
        step.secret.useScrambled { shell ->
            if (clipboardAdapterPort.post(outputOf(shell)).failure) {
                abort("${step.label} could not be copied to clipboard")
            } else {
                copied = true
                userInterfaceAdapterPort.send(
                    outputOf(shellOf(step.label), HIGHLIGHT),
                    outputOf(shellOf(" copied to clipboard."), DEFAULT),
                )
            }
        }
        return copied
    }

    private fun showYolk(yolkView: YolkView, registeredHotkey: RegisteredGlobalHotkey?): Boolean = try {
        liveYolkView.show(yolkView, onCopied = ::reportYolkCopied) { guidedFlowInteraction.awaitNextAction(registeredHotkey, it) }
        true
    } catch (_: YolkClipboardException) {
        abort("Yolk could not be copied to clipboard")
        false
    } catch (_: Exception) {
        abort("Yolk could not be displayed")
        false
    }

    private fun reportYolkCopied() {
        userInterfaceAdapterPort.send(
            outputOf(shellOf("Yolk"), HIGHLIGHT),
            outputOf(shellOf(" copied to clipboard."), DEFAULT),
        )
    }

    private fun abort(reason: String) {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf("$reason - Operation aborted."), OPERATION_ABORTED))
    }

    private fun finish(command: UseCommand) {
        command.invalidateInput()
    }
}
