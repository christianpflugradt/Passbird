package de.pflugradts.passbird.adapter.passwordtree

import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.adapter.keystore.KeyStoreFactory
import de.pflugradts.passbird.adapter.keystore.KeyStoreService
import de.pflugradts.passbird.application.configuration.Configuration
import de.pflugradts.passbird.application.configuration.ReadableConfiguration.Companion.KEYSTORE_FILENAME
import de.pflugradts.passbird.application.configuration.ReadableConfiguration.Companion.PASSWORD_TREE_FILENAME
import de.pflugradts.passbird.application.passwordtree.PasswordTreeEnvelope
import de.pflugradts.passbird.application.passwordtree.PasswordTreePayloadReader
import de.pflugradts.passbird.application.security.AesGcmCipher
import de.pflugradts.passbird.application.useScrambled
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.domain.model.shell.PlainShell.Companion.plainShellOf
import io.mockk.every
import io.mockk.spyk
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import java.nio.file.Files
import java.nio.file.Path

@Tag(INTEGRATION)
class VaultCompatibilityTest {

    // The 7.1.1 release created this synthetic vault through setup and cfixture.
    // @verifies REQ-0042
    @Test
    fun `should reopen a vault created on Passbird 7 point 1 point 1`(@TempDir directory: Path) {
        val keyStorePath = directory.resolve(KEYSTORE_FILENAME)
        copyFixture("keystore.bin", keyStorePath)
        copyFixture("tree.bin", directory.resolve(PASSWORD_TREE_FILENAME))
        val systemOperation = spyk(SystemOperation())
        every { systemOperation.exit(any()) } returns Unit
        val keyStore = KeyStoreService(systemOperation, KeyStoreFactory())
        val key = checkNotNull(keyStore.loadKey(plainShellOf("whyfixture".toCharArray()), keyStorePath).getOrNull())
        val cipher = key.useScrambled { AesGcmCipher(it) }
        val configuration = Configuration(
            adapter = Configuration.Adapter(passwordTree = Configuration.PasswordTree(location = directory.toString())),
        )
        val reader = PasswordTreeReader(
            systemOperation = systemOperation,
            configuration = configuration,
            cryptoProvider = cipher,
            passwordTreeEnvelope = PasswordTreeEnvelope(),
            passwordTreePayloadReader = PasswordTreePayloadReader(configuration, systemOperation),
        )

        val egg = reader.restore().get().toList().single()

        cipher.decrypt(egg.viewEggId()).useScrambled { expectThat(it.asString()) isEqualTo "fixture" }
        cipher.decrypt(egg.viewPassword()).useScrambled { expectThat(it.asString()) isEqualTo "credential-fixture" }
    }

    private fun copyFixture(name: String, destination: Path) {
        checkNotNull(javaClass.getResourceAsStream("/vault-7.1.1/$name")).use { Files.copy(it, destination) }
    }
}
