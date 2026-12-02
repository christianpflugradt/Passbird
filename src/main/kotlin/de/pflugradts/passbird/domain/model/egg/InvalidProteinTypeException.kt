package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.passbird.domain.model.shell.Shell

class InvalidProteinTypeException : RuntimeException("Protein Type must start with a letter and contain only letters and digits")

fun requireValidProteinType(shell: Shell) {
    if (!shell.isIdentifier()) {
        throw InvalidProteinTypeException()
    }
}
