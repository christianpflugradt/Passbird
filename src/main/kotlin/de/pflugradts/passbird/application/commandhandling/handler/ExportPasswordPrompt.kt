package de.pflugradts.passbird.application.commandhandling.handler

import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.service.password.provider.PasswordProvider
import java.util.Arrays

class ExportPasswordPrompt(
    private val configuration: ReadableConfiguration,
    private val passwordProvider: PasswordProvider,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
) {
    internal fun receive(): PasswordPromptResult = when (
        userInterfaceAdapterPort.receive(
            outputOf(shellOf("Generate a random password to encrypt the export file? Y/n\nYour input: ")),
        ).shell.asString()
    ) {
        "y", "Y" -> passwordProvider.createNewPassword(configuration.parsePasswordRequirements()).let {
            PasswordPromptResult.Provided(ExportPassword(it.toChars(), it.asString()))
        }

        else -> manualPassword()
    }
    private fun manualPassword(): PasswordPromptResult {
        val password = userInterfaceAdapterPort.receiveSecurely(
            outputOf(shellOf("Input a password to encrypt the export file.\nYour input: ")),
        ).shell.toChars()
        if (password.isEmpty()) {
            Arrays.fill(password, '\u0000')
            return PasswordPromptResult.Aborted
        }
        val repeated = userInterfaceAdapterPort.receiveSecurely(
            outputOf(shellOf("Repeat the export password.\nYour input: ")),
        ).shell.toChars()
        val passwordsMatch = password.contentEquals(repeated)
        return try {
            if (passwordsMatch) PasswordPromptResult.Provided(ExportPassword(password)) else PasswordPromptResult.Mismatched
        } finally {
            Arrays.fill(repeated, '\u0000')
            if (!passwordsMatch) {
                Arrays.fill(password, '\u0000')
            }
        }
    }
}

internal data class ExportPassword(val value: CharArray, val generated: String? = null)
internal sealed interface PasswordPromptResult {
    data class Provided(val password: ExportPassword) : PasswordPromptResult
    data object Aborted : PasswordPromptResult
    data object Mismatched : PasswordPromptResult
}

private fun Shell.toChars() = CharArray(size) { getChar(it) }
