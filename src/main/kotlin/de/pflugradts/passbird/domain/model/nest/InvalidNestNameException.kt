package de.pflugradts.passbird.domain.model.nest

import de.pflugradts.passbird.domain.model.egg.isIdentifier
import de.pflugradts.passbird.domain.model.shell.Shell

class InvalidNestNameException : RuntimeException("Nest name must start with a letter and contain only letters and digits")

fun requireValidNestName(shell: Shell) {
    if (!shell.isIdentifier()) {
        throw InvalidNestNameException()
    }
}
