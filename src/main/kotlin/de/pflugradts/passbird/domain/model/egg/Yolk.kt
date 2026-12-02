package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.passbird.domain.model.ddd.DomainEntity
import de.pflugradts.passbird.domain.model.shell.EncryptedShell

const val YOLK_SHORT_DIGITS = 6
const val YOLK_LONG_DIGITS = 8

class Yolk private constructor(
    private var secret: EncryptedShell,
    val algorithm: String,
    val digits: Int,
    val periodSeconds: Int,
) : DomainEntity {
    fun viewSecret() = secret.copy()

    companion object {
        fun createYolk(secret: EncryptedShell, algorithm: String = "SHA1", digits: Int = 6, periodSeconds: Int = 30): Yolk {
            require(algorithm.isNotBlank()) { "Missing algorithm" }
            require(digits == YOLK_SHORT_DIGITS || digits == YOLK_LONG_DIGITS) { "Unsupported digits" }
            require(periodSeconds > 0) { "Unsupported period" }
            return Yolk(secret = secret.copy(), algorithm = algorithm, digits = digits, periodSeconds = periodSeconds)
        }
    }
}
