package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.passbird.domain.model.shell.Shell

data class TestYolkData(
    val secret: Shell,
    val algorithm: String = "SHA1",
    val digits: Int = 6,
    val periodSeconds: Int = 30,
)
