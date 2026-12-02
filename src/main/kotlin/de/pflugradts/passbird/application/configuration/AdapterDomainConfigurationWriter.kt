package de.pflugradts.passbird.application.configuration

internal fun ReadableConfiguration.Adapter.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "clipboard" to clipboard.toYamlValue(),
    KEY_STORE to keyStore.toYamlValue(),
    PASSWORD_TREE to passwordTree.toYamlValue(),
    "userInterface" to userInterface.toYamlValue(),
)

internal fun ReadableConfiguration.Clipboard.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "nativeTooling" to nativeTooling.toYamlValue(),
    "reset" to reset.toYamlValue(),
)

internal fun ReadableConfiguration.ClipboardNativeTooling.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
)

internal fun ReadableConfiguration.ClipboardReset.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
    "delaySeconds" to delaySeconds,
)

internal fun ReadableConfiguration.PasswordTree.toYamlValue(): Map<String, Any?> = linkedMapOf(
    LOCATION to location,
    "verifySignature" to verifySignature,
    "verifyChecksum" to verifyChecksum,
)

internal fun ReadableConfiguration.KeyStore.toYamlValue(): Map<String, Any?> = linkedMapOf(
    LOCATION to location,
)

internal fun ReadableConfiguration.UserInterface.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "ansiEscapeCodes" to ansiEscapeCodes.toYamlValue(),
    "audibleBell" to audibleBell,
    "secureInput" to secureInput,
)

internal fun ReadableConfiguration.AnsiEscapeCodes.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
)

internal fun ReadableConfiguration.Domain.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "eggIdMemory" to eggIdMemory.toYamlValue(),
    "protein" to protein.toYamlValue(),
)

internal fun ReadableConfiguration.EggIdMemory.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
    "persisted" to persisted,
    "updateOnFavoriteUse" to updateOnFavoriteUse,
)

internal fun ReadableConfiguration.Protein.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "secureProteinStructureInput" to secureProteinStructureInput,
    "promptForProteinStructureInputToggle" to promptForProteinStructureInputToggle,
    "templates" to templates.map { it.toYamlValue() },
)

internal fun ReadableConfiguration.ProteinTemplate.toYamlValue(): Map<String, Any?> = linkedMapOf<String, Any?>(NAME to name).apply {
    slots.forEach { (slot, value) -> put(slot.toString(), value) }
}
