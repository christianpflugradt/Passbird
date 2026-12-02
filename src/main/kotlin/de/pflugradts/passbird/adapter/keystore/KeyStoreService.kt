package de.pflugradts.passbird.adapter.keystore
import de.pflugradts.passbird.application.KeyStoreAdapterPort
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.domain.model.shell.PlainShell
import de.pflugradts.passbird.domain.model.shell.Shell
import java.nio.file.Path
class KeyStoreService(
    systemOperation: SystemOperation,
    private val keyStoreFactory: KeyStoreFactory,
) : KeyStoreAdapterPort {
    private val keyStorePersistence = KeyStorePersistence(systemOperation)
    override fun loadKey(password: PlainShell, path: Path) = keyStorePersistence.loadKey(
        { keyStoreFactory.pkcs12Instance },
        password,
        path,
    )
    override fun storeKey(password: PlainShell, path: Path) {
        keyStorePersistence.storeKey({ keyStoreFactory.pkcs12Instance }, password, path)
    }
    override fun storeExistingKey(key: Shell, password: PlainShell, path: Path) {
        keyStorePersistence.storeExistingKey(openKeyStore = { keyStoreFactory.pkcs12Instance }, key = key, password = password, path = path)
    }
}
