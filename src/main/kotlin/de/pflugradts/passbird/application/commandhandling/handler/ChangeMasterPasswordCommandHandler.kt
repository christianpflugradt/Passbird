package de.pflugradts.passbird.application.commandhandling.handler
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.KeyStoreAdapterPort
import de.pflugradts.passbird.application.SecureInputUnavailableException
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.command.ChangeMasterPasswordCommand
import de.pflugradts.passbird.application.failure.CommandFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.application.security.KeyStoreAuthenticationService
import de.pflugradts.passbird.domain.model.shell.PlainShell
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.EVENT_HANDLED
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
class ChangeMasterPasswordCommandHandler(
    private val keyStoreAdapterPort: KeyStoreAdapterPort,
    private val keyStoreAuthenticationService: KeyStoreAuthenticationService,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val commandExecutionTracker: CommandExecutionTracker,
) : TypedCommandHandler<ChangeMasterPasswordCommand>(ChangeMasterPasswordCommand::class.java) {
    override fun handleCommand(command: ChangeMasterPasswordCommand) {
        userInterfaceAdapterPort.sendLineBreak()
        userInterfaceAdapterPort.send(outputOf(shellOf(KEYSTORE_PREAMBLE)))
        userInterfaceAdapterPort.sendLineBreak()
        val authenticationResult = keyStoreAuthenticationService.authenticate(maxAttempts = 1, prompt = "Enter current key: ")
        val key = authenticationResult.getOrNull()
        if (key == null) {
            abort(
                if (authenticationResult.exceptionOrNull() is SecureInputUnavailableException) {
                    OPERATION_ABORTED_MESSAGE
                } else {
                    "Current key is incorrect - Operation aborted."
                },
            )
        } else {
            try {
                changeMasterPassword(key)
            } finally {
                key.scramble()
            }
        }
    }
    private fun changeMasterPassword(key: Shell) {
        val newPassword = receiveNewPassword()
        if (newPassword != null && storeKey(key, newPassword)) {
            userInterfaceAdapterPort.send(outputOf(shellOf("Keystore successfully updated."), EVENT_HANDLED))
            userInterfaceAdapterPort.sendLineBreak()
        }
    }
    private fun storeKey(key: Shell, newPassword: PlainShell): Boolean {
        val storeFailure = tryCatching {
            keyStoreAdapterPort.storeExistingKey(key, newPassword, keyStoreAuthenticationService.keyStorePath())
        }.exceptionOrNull()
        if (storeFailure != null) {
            commandExecutionTracker.markFailure()
            reportFailure(CommandFailure(storeFailure))
            abort(OPERATION_ABORTED_MESSAGE)
        }
        return storeFailure == null
    }
    private fun receiveNewPassword(): PlainShell? {
        var input: Input? = null
        return try {
            input = userInterfaceAdapterPort.receiveSecurely(outputOf(shellOf("Enter new key: ")))
            if (input.isEmpty) {
                input.invalidate()
                abort("Empty input - Operation aborted.")
                null
            } else {
                confirmedPassword(input, userInterfaceAdapterPort.receiveSecurely(outputOf(shellOf("Enter new key again: "))))
            }
        } catch (_: SecureInputUnavailableException) {
            input?.invalidate()
            abort(OPERATION_ABORTED_MESSAGE)
            null
        }
    }
    private fun confirmedPassword(input: Input, repeatedInput: Input): PlainShell? {
        val mismatch = when {
            repeatedInput.isEmpty -> "Empty input - Operation aborted."
            input != repeatedInput -> "Your inputs do not match - Operation aborted."
            else -> null
        }
        return if (mismatch == null) {
            val password = input.toPlainShell()
            repeatedInput.invalidate()
            userInterfaceAdapterPort.sendLineBreak()
            password
        } else {
            input.invalidate()
            repeatedInput.invalidate()
            abort(mismatch)
            null
        }
    }
    private fun abort(message: String) {
        commandExecutionTracker.markAborted()
        userInterfaceAdapterPort.send(outputOf(shellOf(message), OPERATION_ABORTED))
        userInterfaceAdapterPort.sendLineBreak()
    }
    private companion object {
        const val KEYSTORE_PREAMBLE =
            "Your Passbird Keystore will be secured by a master password. This master password gives access to all " +
                "passwords stored in Passbird. If you lose this password, you will not be able to access any passwords " +
                "stored in Passbird. Choose your master password wisely. You have to input your master password twice. " +
                "Your input will be hidden unless secure input is disabled in your configuration."
    }
}

private const val OPERATION_ABORTED_MESSAGE = "Operation aborted."
