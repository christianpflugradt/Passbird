package de.pflugradts.passbird.application.commandhandling.handler.egg

import de.pflugradts.passbird.application.GlobalHotkeyAdapterPort
import de.pflugradts.passbird.application.RegisteredGlobalHotkey
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.DEFAULT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.SPECIAL
import java.util.Locale

class GuidedFlowInteraction(
    private val configuration: ReadableConfiguration,
    private val globalHotkeyAdapterPort: GlobalHotkeyAdapterPort,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val registerInteraction: () -> Unit,
) {
    private val globalHotkey get() = configuration.application.flow.globalHotkey

    fun registerHotkeyIfNeeded(stepCount: Int): RegisteredGlobalHotkey? {
        if (stepCount <= 1 || !globalHotkey.enabled) {
            return null
        }
        return globalHotkeyAdapterPort.register(hotkeyKeyChar())
    }

    fun renderInstruction(stepCount: Int, hotkeyRegistered: Boolean) {
        if (stepCount <= 1) return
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

    fun awaitNextAction(registeredHotkey: RegisteredGlobalHotkey?, milliseconds: Long): Boolean {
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

    private fun hotkeyKey() = globalHotkey.key.uppercase(Locale.ROOT)
    private fun hotkeyKeyChar() = hotkeyKey().single()

    companion object {
        const val WAIT_FOREVER_MILLISECONDS = Long.MAX_VALUE
        private const val POLL_INTERVAL_MILLISECONDS = 50L
    }
}
