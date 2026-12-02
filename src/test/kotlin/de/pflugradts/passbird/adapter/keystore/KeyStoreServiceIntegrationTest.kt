package de.pflugradts.passbird.adapter.keystore

import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.application.util.posixPermissionsIfSupported
import de.pflugradts.passbird.domain.model.shell.PlainShell.Companion.plainShellOf
import io.mockk.every
import io.mockk.spyk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isNotEqualTo
import strikt.assertions.isTrue
import strikt.java.exists
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermission.OWNER_READ
import java.nio.file.attribute.PosixFilePermission.OWNER_WRITE
import java.util.UUID

@Tag(INTEGRATION)
class KeyStoreServiceIntegrationTest {

    private var keyStoreService: KeyStoreService? = null
    private var tempKeyStoreDirectory: String? = null
    private var keyStoreFile: String? = null

    @BeforeEach
    fun setup() {
        keyStoreService = KeyStoreService(SystemOperation(), KeyStoreFactory())
        tempKeyStoreDirectory = UUID.randomUUID().toString()
        keyStoreFile = tempKeyStoreDirectory + File.separator + ReadableConfiguration.KEYSTORE_FILENAME
        expectThat(File(tempKeyStoreDirectory!!).mkdir()).isTrue()
    }

    @AfterEach
    fun cleanup() {
        expectThat(File(keyStoreFile!!).delete()).isTrue()
        expectThat(File(tempKeyStoreDirectory!!).delete()).isTrue()
    }

    // @verifies REQ-0007, REQ-0026
    @Test
    fun `should write to and read from key store`() {
        // given
        val password = "p4s5wrD"
        val oneTimePasswordPlainShell1 = plainShellOf(password.toCharArray())
        val oneTimePasswordPlainShell2 = plainShellOf(password.toCharArray())
        val path = Paths.get(keyStoreFile!!)
        val expectedByteArraySize = KEYSTORE_KEY_BITS / 8
        expectThat(oneTimePasswordPlainShell1.toCharArray()) isEqualTo password.toCharArray()
        expectThat(oneTimePasswordPlainShell2.toCharArray()) isEqualTo password.toCharArray()

        // when
        val actualStoreResult = tryCatching { keyStoreService!!.storeKey(oneTimePasswordPlainShell1, path) }
        posixPermissionsIfSupported(path)?.let {
            expectThat(it) isEqualTo setOf(OWNER_READ, OWNER_WRITE)
        }
        val actualLoadResult = keyStoreService!!.loadKey(oneTimePasswordPlainShell2, path)

        // then
        expectThat(File(keyStoreFile!!)).exists()
        expectThat(actualStoreResult.success).isTrue()
        expectThat(actualLoadResult.success).isTrue()
        expectThat(actualLoadResult.getOrNull()?.size) isEqualTo expectedByteArraySize
        expectThat(oneTimePasswordPlainShell1.toCharArray()) isNotEqualTo password.toCharArray()
        expectThat(oneTimePasswordPlainShell2.toCharArray()) isNotEqualTo password.toCharArray()
    }

    @Test
    fun `should scramble password after failed key loading`() {
        // given
        val correctPassword = plainShellOf("p4s5wrD".toCharArray())
        val invalidPassword = plainShellOf("invalid".toCharArray())
        val path = Paths.get(keyStoreFile!!)

        // when
        val actualStoreResult = tryCatching { keyStoreService!!.storeKey(correctPassword, path) }
        val actualLoadResult = keyStoreService!!.loadKey(invalidPassword, path)

        // then
        expectThat(actualStoreResult.success).isTrue()
        expectThat(actualLoadResult.success).isFalse()
        expectThat(invalidPassword.toCharArray()) isNotEqualTo "invalid".toCharArray()
    }

    @Test
    fun `should rotate key store password without changing stored secret`() {
        // given
        val oldPassword = "p4s5wrD"
        val newPassword = "n3wp4s5"
        val path = Paths.get(keyStoreFile!!)
        val oldPasswordForStore = plainShellOf(oldPassword.toCharArray())
        val oldPasswordForLoad = plainShellOf(oldPassword.toCharArray())
        val oldPasswordForFailingLoad = plainShellOf(oldPassword.toCharArray())
        val newPasswordForStore = plainShellOf(newPassword.toCharArray())
        val newPasswordForLoad = plainShellOf(newPassword.toCharArray())

        // when
        expectThat(tryCatching { keyStoreService!!.storeKey(oldPasswordForStore, path) }.success).isTrue()
        val originalSecret = keyStoreService!!.loadKey(oldPasswordForLoad, path).getOrNull()!!
        expectThat(tryCatching { keyStoreService!!.storeExistingKey(originalSecret.copy(), newPasswordForStore, path) }.success).isTrue()
        val oldPasswordLoad = keyStoreService!!.loadKey(oldPasswordForFailingLoad, path)
        val newPasswordLoad = keyStoreService!!.loadKey(newPasswordForLoad, path)

        // then
        expectThat(oldPasswordLoad.success).isFalse()
        expectThat(newPasswordLoad.success).isTrue()
        expectThat(newPasswordLoad.getOrNull()) isEqualTo originalSecret
        expectThat(oldPasswordForStore.toCharArray()) isNotEqualTo oldPassword.toCharArray()
        expectThat(oldPasswordForLoad.toCharArray()) isNotEqualTo oldPassword.toCharArray()
        expectThat(oldPasswordForFailingLoad.toCharArray()) isNotEqualTo oldPassword.toCharArray()
        expectThat(newPasswordForStore.toCharArray()) isNotEqualTo newPassword.toCharArray()
        expectThat(newPasswordForLoad.toCharArray()) isNotEqualTo newPassword.toCharArray()
    }

    // @verifies REQ-0080
    @Test
    fun `should keep old key store and password tree intact when replacing the key store fails`() {
        // given
        val oldPassword = "p4s5wrD"
        val path = Paths.get(keyStoreFile!!)
        val treePath = Paths.get(tempKeyStoreDirectory!!, "passbird.db")
        val treeBytes = byteArrayOf(1, 2, 3, 4, 5)
        Files.write(treePath, treeBytes)
        expectThat(tryCatching { keyStoreService!!.storeKey(plainShellOf(oldPassword.toCharArray()), path) }.success).isTrue()
        val originalSecret = keyStoreService!!.loadKey(plainShellOf(oldPassword.toCharArray()), path).getOrNull()!!
        val keyStoreBytes = Files.readAllBytes(path)
        val failingSystemOperation = spyk(SystemOperation())
        every { failingSystemOperation.newOutputStream(any()) } answers {
            val delegate = callOriginal()
            object : OutputStream() {
                override fun write(b: Int) {
                    delegate.write(b)
                    throw IOException("disk full")
                }
            }
        }
        val failingKeyStoreService = KeyStoreService(failingSystemOperation, KeyStoreFactory())

        // when
        val actualStoreResult = tryCatching {
            failingKeyStoreService.storeExistingKey(originalSecret.copy(), plainShellOf("n3wp4s5".toCharArray()), path)
        }
        val actualLoadResult = keyStoreService!!.loadKey(plainShellOf(oldPassword.toCharArray()), path)
        val newPasswordLoad = keyStoreService!!.loadKey(plainShellOf("n3wp4s5".toCharArray()), path)

        // then
        expectThat(actualStoreResult.success).isFalse()
        expectThat(Files.readAllBytes(path).toList()) isEqualTo keyStoreBytes.toList()
        expectThat(actualLoadResult.getOrNull()) isEqualTo originalSecret
        expectThat(newPasswordLoad.success).isFalse()
        expectThat(Files.readAllBytes(treePath).toList()) isEqualTo treeBytes.toList()
        expectThat(File(tempKeyStoreDirectory!!).list()!!.toSet()) isEqualTo setOf(path.fileName.toString(), treePath.fileName.toString())
        Files.delete(treePath)
    }
}
