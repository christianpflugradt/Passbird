package de.pflugradts.passbird.adapter.passwordtree
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.configuration.ReadableConfiguration.Companion.PASSWORD_TREE_FILENAME
import de.pflugradts.passbird.application.failure.DecryptPasswordTreeFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.application.passwordtree.PasswordTreeEnvelope
import de.pflugradts.passbird.application.passwordtree.PasswordTreePayloadReader
import de.pflugradts.passbird.application.toDirectory
import de.pflugradts.passbird.application.toFileName
import de.pflugradts.passbird.application.util.FAILURE_EXIT_STATUS
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.domain.model.shell.EncryptedShell.Companion.encryptedShellOf
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.emptyShell
import de.pflugradts.passbird.domain.service.password.encryption.CryptoProvider
import de.pflugradts.passbird.domain.service.password.tree.EggStreamSupplier
class PasswordTreeReader(
    private val systemOperation: SystemOperation,
    private val configuration: ReadableConfiguration,
    private val cryptoProvider: CryptoProvider,
    private val passwordTreeEnvelope: PasswordTreeEnvelope,
    private val passwordTreePayloadReader: PasswordTreePayloadReader,
) {
    private val filePath get() =
        systemOperation.resolvePath(configuration.adapter.passwordTree.location.toDirectory(), PASSWORD_TREE_FILENAME.toFileName())
    fun restore(): EggStreamSupplier {
        val shell = readFromDisk()
        val snapshot = tryCatching {
            try {
                passwordTreePayloadReader.read(shell)
            } finally {
                shell.scramble()
            }
        }
            .onFailure(::abortRestore)
            .getOrThrow()
        return EggStreamSupplier(
            delegate = { snapshot.eggs.stream() },
            memory = snapshot.memory,
            favorites = snapshot.favorites,
            nests = snapshot.nests,
        )
    }

    private fun readFromDisk() = tryCatching { if (systemOperation.exists(filePath)) decryptStoredPasswordTree() else emptyShell() }
        .onFailure(::abortRestore)
        .getOrThrow()
    private fun decryptStoredPasswordTree(): Shell {
        val storedBytes = systemOperation.readBytesFromFile(filePath)
        check(storedBytes.isNotEmpty() && passwordTreeEnvelope.isCurrent(storedBytes)) { "Unsupported password tree format." }
        return cryptoProvider.decrypt(encryptedShellOf(passwordTreeEnvelope.unwrap(storedBytes)))
    }
    private fun abortRestore(ex: Exception): Nothing {
        reportFailure(DecryptPasswordTreeFailure(filePath, ex))
        systemOperation.exit(FAILURE_EXIT_STATUS)
        throw ex
    }
}
