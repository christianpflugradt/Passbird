package de.pflugradts.passbird.application.configuration

import org.snakeyaml.engine.v2.api.Dump
import org.snakeyaml.engine.v2.api.DumpSettings
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.common.FlowStyle
import java.io.InputStream

class ConfigurationYamlMapper {
    private val load = Load(LoadSettings.builder().build())
    private val dump = Dump(
        DumpSettings.builder()
            .setDefaultFlowStyle(FlowStyle.BLOCK)
            .build(),
    )

    fun readConfiguration(inputStream: InputStream): Configuration = inputStream.use { stream ->
        (load.loadFromInputStream(stream) ?: throw IllegalArgumentException("Configuration is empty"))
            .toNode(CONFIGURATION)
            .toConfiguration()
            .validate()
    }

    fun writeConfiguration(configuration: ReadableConfiguration): String = dump.dumpToString(configuration.toYamlValue())
}

class UnrecognizedConfigurationPropertyException(propertyPath: String) :
    IllegalArgumentException("Unrecognized field \"$propertyPath\"")

internal fun Any.toNode(path: String): ConfigurationNode {
    require(this is Map<*, *>) { "Configuration must be a YAML mapping" }
    return ConfigurationNode(
        entries.associate { (key, value) ->
            (key?.toString() ?: throw IllegalArgumentException("Configuration contains invalid property name at $path")) to value
        }.toMutableMap(),
        path,
    )
}

internal fun ConfigurationNode.toConfiguration() = Configuration(
    application = nested("application")?.toApplication() ?: Configuration.Application(),
    adapter = nested("adapter")?.toAdapter() ?: Configuration.Adapter(),
    domain = nested("domain")?.toDomain() ?: Configuration.Domain(),
).also { ensureFullyConsumed() }

internal class ConfigurationNode(
    val values: MutableMap<String, Any?>,
    val path: String,
) {
    fun nested(name: String): ConfigurationNode? = values.remove(name)?.toNode("$path.$name")

    fun string(name: String): String? = values.remove(name)?.let { value ->
        value as? String ?: throw IllegalArgumentException("$path.$name must be a string")
    }

    fun nullableString(name: String): String? = when (val value = values.remove(name)) {
        null -> null
        is String -> value
        else -> throw IllegalArgumentException("$path.$name must be a string")
    }

    fun boolean(name: String): Boolean? = values.remove(name)?.let { value ->
        value as? Boolean ?: throw IllegalArgumentException("$path.$name must be a boolean")
    }

    fun int(name: String): Int? = values.remove(name)?.toInt("$path.$name")

    fun nullableInt(name: String): Int? = int(name)

    fun list(name: String): List<Any>? = values.remove(name)?.let { value ->
        val items = value as? List<*> ?: throw IllegalArgumentException("$path.$name must be a list")
        items.mapIndexed { index, item -> item ?: throw IllegalArgumentException("$path.$name[$index] must not be null") }
    }

    fun ensureFullyConsumed() {
        values.keys.firstOrNull()?.let { key ->
            throw UnrecognizedConfigurationPropertyException("$path.$key".removePrefix("configuration."))
        }
    }
}

internal fun Any.toInt(path: String): Int = when (this) {
    is Byte -> toInt()
    is Short -> toInt()
    is Int -> this
    is Long -> toInt().takeIf { it.toLong() == this } ?: throw IllegalArgumentException("$path must be an integer")
    else -> throw IllegalArgumentException("$path must be an integer")
}

internal const val ENABLED = "enabled"
internal const val LOCATION = "location"
internal const val PASSWORD_TREE = "passwordTree"
internal const val NUMBER_OF_BACKUPS = "numberOfBackups"
internal const val NAME = "name"
internal const val LENGTH = "length"
internal const val KEY_STORE = "keyStore"
internal const val CONFIGURATION = "configuration"
