package de.pflugradts.passbird.application.configuration
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.RunContext
import de.pflugradts.passbird.application.configuration.ReadableConfiguration.Companion.CONFIGURATION_FILENAME
import de.pflugradts.passbird.application.failure.ConfigurationFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.application.toFileName
import de.pflugradts.passbird.application.util.FAILURE_EXIT_STATUS
import de.pflugradts.passbird.application.util.SystemOperation
class ConfigurationFactory(
    private val systemOperation: SystemOperation,
    private val runContext: RunContext,
    private val configurationYamlMapper: ConfigurationYamlMapper = ConfigurationYamlMapper(),
) {
    private val filePath get() = systemOperation.resolvePath(
        runContext.homeDirectory,
        CONFIGURATION_FILENAME.toFileName(),
    )
    fun loadConfiguration() = if (!systemOperation.exists(filePath)) {
        Configuration(template = true)
    } else {
        configurationFromFile()
    }
    private fun configurationFromFile(): Configuration {
        val result = tryCatching { filePath.toFile().inputStream().use(configurationYamlMapper::readConfiguration) }
        val failure = result.exceptionOrNull()
        if (failure != null) {
            reportFailure(ConfigurationFailure(failure))
            systemOperation.exit(FAILURE_EXIT_STATUS)
            throw failure
        }
        return result.getOrThrow()
    }
}
