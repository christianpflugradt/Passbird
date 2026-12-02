package de.pflugradts.passbird.application.configuration

internal fun ConfigurationNode.toAdapter() = Configuration.Adapter(
    clipboard = nested("clipboard")?.toClipboard() ?: Configuration.Clipboard(),
    keyStore = nested(KEY_STORE)?.toKeyStore() ?: Configuration.KeyStore(),
    passwordTree = nested(PASSWORD_TREE)?.toPasswordTree() ?: Configuration.PasswordTree(),
    userInterface = nested("userInterface")?.toUserInterface() ?: Configuration.UserInterface(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toClipboard() = Configuration.Clipboard(
    nativeTooling = nested("nativeTooling")?.toClipboardNativeTooling() ?: Configuration.ClipboardNativeTooling(),
    reset = nested("reset")?.toClipboardReset() ?: Configuration.ClipboardReset(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toClipboardNativeTooling() = Configuration.ClipboardNativeTooling(
    enabled = boolean(ENABLED) ?: Configuration.ClipboardNativeTooling().enabled,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toClipboardReset() = Configuration.ClipboardReset(
    enabled = boolean(ENABLED) ?: Configuration.ClipboardReset().enabled,
    delaySeconds = int("delaySeconds") ?: Configuration.ClipboardReset().delaySeconds,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toPasswordTree() = Configuration.PasswordTree(
    location = string(LOCATION) ?: Configuration.PasswordTree().location,
    verifySignature = boolean("verifySignature") ?: Configuration.PasswordTree().verifySignature,
    verifyChecksum = boolean("verifyChecksum") ?: Configuration.PasswordTree().verifyChecksum,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toKeyStore() = Configuration.KeyStore(
    location = string(LOCATION) ?: Configuration.KeyStore().location,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toUserInterface() = Configuration.UserInterface(
    ansiEscapeCodes = nested("ansiEscapeCodes")?.toAnsiEscapeCodes() ?: Configuration.AnsiEscapeCodes(),
    audibleBell = boolean("audibleBell") ?: Configuration.UserInterface().audibleBell,
    secureInput = boolean("secureInput") ?: Configuration.UserInterface().secureInput,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toAnsiEscapeCodes() = Configuration.AnsiEscapeCodes(
    enabled = boolean(ENABLED) ?: Configuration.AnsiEscapeCodes().enabled,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toDomain() = Configuration.Domain(
    eggIdMemory = nested("eggIdMemory")?.toEggIdMemory() ?: Configuration.EggIdMemory(),
    protein = nested("protein")?.toProtein() ?: Configuration.Protein(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toEggIdMemory() = Configuration.EggIdMemory(
    enabled = boolean(ENABLED) ?: Configuration.EggIdMemory().enabled,
    persisted = boolean("persisted") ?: Configuration.EggIdMemory().persisted,
    updateOnFavoriteUse = boolean("updateOnFavoriteUse") ?: Configuration.EggIdMemory().updateOnFavoriteUse,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toProtein() = Configuration.Protein(
    secureProteinStructureInput = boolean("secureProteinStructureInput")
        ?: Configuration.Protein().secureProteinStructureInput,
    promptForProteinStructureInputToggle = boolean("promptForProteinStructureInputToggle")
        ?: Configuration.Protein().promptForProteinStructureInputToggle,
    templates = list("templates")?.mapIndexed { index, item ->
        item.toNode("$path.templates[$index]").toProteinTemplate()
    }.orEmpty(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toProteinTemplate(): Configuration.ProteinTemplate {
    val name = string(NAME) ?: Configuration.ProteinTemplate().name
    val template = Configuration.ProteinTemplate(name = name)
    val slots = values.toMap()
    values.clear()
    slots.forEach { (key, value) ->
        template.putSlot(key, value as? String ?: throw IllegalArgumentException("Protein template '$name' contains invalid slot"))
    }
    ensureFullyConsumed()
    return template
}
