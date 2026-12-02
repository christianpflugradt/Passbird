package de.pflugradts.passbird.application.commandhandling.handler.egg

import de.pflugradts.passbird.application.ClipboardAdapterPort
import de.pflugradts.passbird.application.GlobalHotkeyAdapterPort
import de.pflugradts.passbird.application.RegisteredGlobalHotkey
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.UseCommand
import de.pflugradts.passbird.application.commandhandling.handler.TypedCommandHandler
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.useScrambled
import de.pflugradts.passbird.application.yolk.LiveYolkView
import de.pflugradts.passbird.application.yolk.YolkClipboardException
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.DEFAULT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.SPECIAL
import de.pflugradts.passbird.domain.service.password.PasswordService
import de.pflugradts.passbird.domain.service.password.PasswordService.EggNotExistsAction.CREATE_ENTRY_NOT_EXISTS_EVENT
import de.pflugradts.passbird.domain.service.password.YolkView
import java.util.Locale

class UseCommandHandler(
    private val configuration: ReadableConfiguration,
    private val passwordService: PasswordService,
    private val clipboardAdapterPort: ClipboardAdapterPort,
    private val globalHotkeyAdapterPort: GlobalHotkeyAdapterPort,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val registerInteraction: () -> Unit,
    private val liveYolkView: LiveYolkView,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<UseCommand>(UseCommand::class.java) {
    private val globalHotkey get() = configuration.application.flow.globalHotkey

    override fun handleCommand(command: UseCommand) {
        try {
            if (passwordService.eggExists(command.argument, CREATE_ENTRY_NOT_EXISTS_EVENT)) {
                runFlow(command.argument)
            }
        } finally {
            finish(command)
        }
    }

    private fun runFlow(eggId: Shell) {
        val steps = flowSteps(eggId)
        if (steps.isEmpty()) {
            abort("Guided flow could not be continued")
        } else {
            runSteps(steps)
        }
    }

    private fun runSteps(steps: List<Step>) {
        val registeredHotkey = registerHotkeyIfNeeded(steps)
        try {
            renderInstruction(steps, registeredHotkey != null)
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

    private fun flowSteps(eggId: Shell): List<Step> = buildList {
        val loginStructure = passwordService.viewProteinStructure(eggId, slotAt(configuration.application.flow.loginProteinSlot))
        if (loginStructure.isPresent && loginStructure.get().isNotEmpty) {
            add(Step.Copy("Login", loginStructure.get().copy()))
        }
        val password = passwordService.viewPassword(eggId).orNull()
        if (password != null) {
            add(Step.Copy("Password", password.copy()))
        }
        passwordService.viewYolk(eggId).orNull()?.let { add(Step.Yolk(it)) }
    }

    private fun renderInstruction(steps: List<Step>, hotkeyRegistered: Boolean) {
        if (steps.size <= 1) return
        userInterfaceAdapterPort.sendLineBreak()
        when {
            !globalHotkey.enabled -> {
                userInterfaceAdapterPort.send(outputOf(shellOf("Press Enter to continue.")))
            }

            !hotkeyRegistered -> {
                val key = hotkeyKey()
                userInterfaceAdapterPort.send(outputOf(shellOf("Global hotkey Ctrl+Shift+$key could not be registered."), SPECIAL))
                userInterfaceAdapterPort.send(outputOf(shellOf("Press Enter to continue."), DEFAULT))
            }

            else -> {
                val key = hotkeyKey()
                userInterfaceAdapterPort.send(
                    outputOf(shellOf("Ctrl+Shift+$key"), HIGHLIGHT),
                    outputOf(shellOf(" or "), DEFAULT),
                    outputOf(shellOf("Enter"), HIGHLIGHT),
                    outputOf(shellOf(" to continue"), DEFAULT),
                )
            }
        }
        userInterfaceAdapterPort.sendLineBreak()
    }

    private fun registerHotkeyIfNeeded(steps: List<Step>): RegisteredGlobalHotkey? {
        if (steps.size <= 1 || !globalHotkey.enabled) {
            return null
        }
        return globalHotkeyAdapterPort.register(hotkeyKeyChar())
    }

    private fun execute(step: Step, registeredHotkey: RegisteredGlobalHotkey?, hasMoreSteps: Boolean): Boolean = when (step) {
        is Step.Copy -> copy(step, registeredHotkey, hasMoreSteps)
        is Step.Yolk -> showYolk(step.yolkView, registeredHotkey)
    }

    private fun copy(step: Step.Copy, registeredHotkey: RegisteredGlobalHotkey?, hasMoreSteps: Boolean): Boolean =
        copyToClipboard(step) && (!hasMoreSteps || awaitNextAction(registeredHotkey, WAIT_FOREVER_MILLISECONDS))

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
        liveYolkView.show(yolkView, onCopied = ::reportYolkCopied) { awaitNextAction(registeredHotkey, it) }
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

    private fun awaitNextAction(registeredHotkey: RegisteredGlobalHotkey?, milliseconds: Long): Boolean {
        var remainingMilliseconds = milliseconds
        var interacted: Boolean
        do {
            val pollInterval = remainingMilliseconds.coerceAtMost(POLL_INTERVAL_MILLISECONDS)
            interacted = registeredHotkey?.awaitWithin(pollInterval) == true ||
                userInterfaceAdapterPort.receiveNextActionWithin(hotkeyKeyChar(), pollInterval)
            if (!interacted && remainingMilliseconds != WAIT_FOREVER_MILLISECONDS) {
                remainingMilliseconds -= pollInterval
            }
        } while (!interacted && remainingMilliseconds != 0L)
        if (interacted) {
            registerInteraction()
        }
        return interacted
    }

    private fun abort(reason: String) {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf("$reason - Operation aborted."), OPERATION_ABORTED))
    }

    private fun finish(command: UseCommand) {
        command.invalidateInput()
    }

    private fun hotkeyKey() = globalHotkey.key.uppercase(Locale.ROOT)
    private fun hotkeyKeyChar() = hotkeyKey().single()

    private sealed interface Step {
        data class Copy(val label: String, val secret: Shell) : Step
        data class Yolk(val yolkView: YolkView) : Step
    }

    companion object {
        private const val POLL_INTERVAL_MILLISECONDS = 50L
        private const val WAIT_FOREVER_MILLISECONDS = Long.MAX_VALUE
    }
}
