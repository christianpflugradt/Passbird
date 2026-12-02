package de.pflugradts.passbird.application.security
import de.pflugradts.passbird.application.failure.LoginFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.application.util.FAILURE_EXIT_STATUS
import de.pflugradts.passbird.application.util.SystemOperation
class CryptoProviderFactory(
    private val keyStoreAuthenticationService: KeyStoreAuthenticationService,
    private val systemOperation: SystemOperation,
) {
    fun createCryptoProvider() = keyStoreAuthenticationService.authenticate(maxAttempts = MAX_LOGIN_ATTEMPTS)
        .map { AesGcmCipher(it) }
        .onFailure {
            reportFailure(LoginFailure(MAX_LOGIN_ATTEMPTS))
            systemOperation.exit(FAILURE_EXIT_STATUS)
        }
        .getOrThrow()
}

private const val MAX_LOGIN_ATTEMPTS = 3
