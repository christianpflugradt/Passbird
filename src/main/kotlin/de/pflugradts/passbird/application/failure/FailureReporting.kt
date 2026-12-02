package de.pflugradts.passbird.application.failure

import de.pflugradts.kotlinextensions.orNullText
import de.pflugradts.passbird.application.configuration.UnrecognizedConfigurationPropertyException
import de.pflugradts.passbird.application.failure.HomeDirectoryFailureCase.DOES_NOT_EXIST
import de.pflugradts.passbird.application.failure.HomeDirectoryFailureCase.IS_NOT_A_DIRECTORY
import de.pflugradts.passbird.application.failure.HomeDirectoryFailureCase.IS_NULL
import de.pflugradts.passbird.domain.model.egg.InvalidEggIdException
import kotlin.io.path.name

fun reportFailure(failure: Failure) {
    when (failure) {
        is ChecksumFailure -> reportChecksumFailure(failure)
        is ClipboardFailure -> reportClipboardFailure(failure)
        is CommandFailure -> reportCommandFailure(failure)
        is ConfigurationFailure -> reportConfigurationFailure(failure)
        is DecryptPasswordTreeFailure -> reportDecryptPasswordTreeFailure(failure)
        is ExportFailure -> reportExportFailure(failure)
        is HomeDirectoryFailure -> reportHomeDirectoryFailure(failure)
        is InitialNestSlotFailure -> reportInitialNestSlotFailure(failure)
        is ImportFailure -> reportImportFailure(failure)
        is LoginFailure -> reportLoginFailure(failure)
        is SignatureCheckFailure -> reportSignatureCheckFailure(failure)
        is WritePasswordTreeFailure -> reportWritePasswordTreeFailure(failure)
    }
}

private fun reportChecksumFailure(checksumFailure: ChecksumFailure) {
    err("Checksum of Password Tree could not be verified.")
    if (checksumFailure.critical) {
        err(
            "Shutting down due to checksum failure. If you still think this is a valid Passbird Tree, " +
                "you can set the verifyChecksum option in your configuration to false.",
        )
    }
}
private fun reportClipboardFailure(clipboardFailure: ClipboardFailure) {
    err("Clipboard could not be updated. Please check your Java version. Exception: ${clipboardFailure.ex.message.orNullText()}")
}
private fun reportCommandFailure(commandFailure: CommandFailure) {
    err("Command execution failed: ${commandFailure.ex.message.orNullText()}")
}
private fun reportConfigurationFailure(configurationFailure: ConfigurationFailure) {
    if (
        configurationFailure.ex is UnrecognizedConfigurationPropertyException
    ) {
        err(
            "Configuration contains unrecognized property and will not be used. Please remove the unrecognized field " +
                "before restarting Passbird: ${configurationFailure.ex.message?.substringBefore("(").orNullText()}",
        )
    } else {
        err("Configuration could not be loaded: ${configurationFailure.ex.message.orNullText()}")
    }
}
private fun reportDecryptPasswordTreeFailure(passwordTreeFailure: DecryptPasswordTreeFailure) {
    err("Password Tree at '${passwordTreeFailure.path.name}' could not be decrypted: ${passwordTreeFailure.ex.message.orNullText()}")
}
private fun reportExportFailure(exportFailure: ExportFailure) {
    err("Password Tree could not be exported: ${exportFailure.ex.message.orNullText()}")
}
private fun reportHomeDirectoryFailure(homeDirectoryFailure: HomeDirectoryFailure) {
    err(
        "Shutting down: " + when (homeDirectoryFailure.case) {
            IS_NULL -> "No home directory was given upon starting Passbird."
            DOES_NOT_EXIST -> "Specified home directory does not exist: ${homeDirectoryFailure.homeDirectory.orNullText()}"
            IS_NOT_A_DIRECTORY -> "Specified home directory is actually not a directory: ${homeDirectoryFailure.homeDirectory.orNullText()}"
        },
    )
}
private fun reportInitialNestSlotFailure(initialNestSlotFailure: InitialNestSlotFailure) {
    err("Shutting down: Specified initial Nest Slot is not supported: ${initialNestSlotFailure.initialNestSlot}")
}
private fun reportImportFailure(importFailure: ImportFailure) {
    if (importFailure.ex is InvalidEggIdException) {
        err(
            "Password Tree could not be imported because at least one eggId contains digits or special characters. " +
                "Please correct invalid eggIds and try again. Erroneous eggId: ${importFailure.ex.eggIdShell.asString()}",
        )
    } else {
        err("Password Tree could not be imported.")
    }
}
private fun reportLoginFailure(loginFailure: LoginFailure) {
    err("Login failed. Shutting down after ${loginFailure.attempts} unsuccessful attempts.")
}
private fun reportSignatureCheckFailure(signatureCheckFailure: SignatureCheckFailure) {
    err("Signature of Password Tree could not be verified.")
    if (signatureCheckFailure.critical) {
        err(
            "Shutting down due to signature failure. If you still think this is a valid Passbird Tree," +
                "you can set the verifySignature option in your configuration to false.",
        )
    }
}
private fun reportWritePasswordTreeFailure(writePasswordTreeFailure: WritePasswordTreeFailure) {
    err("Password Tree could not be synced: ${writePasswordTreeFailure.ex.message.orNullText()}")
}

private fun err(message: String) = System.err.println(message)
