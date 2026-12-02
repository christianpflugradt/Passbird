package de.pflugradts.passbird.application.boot.setup

import de.pflugradts.passbird.application.Directory
import de.pflugradts.passbird.application.configuration.ConfigurationSync

data class ConfigurationTarget(val sync: ConfigurationSync, val directory: Directory)
