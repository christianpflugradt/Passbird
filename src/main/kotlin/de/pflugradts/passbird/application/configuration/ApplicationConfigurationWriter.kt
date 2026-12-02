package de.pflugradts.passbird.application.configuration

internal fun ReadableConfiguration.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "application" to application.toYamlValue(),
    "adapter" to adapter.toYamlValue(),
    "domain" to domain.toYamlValue(),
)

internal fun ReadableConfiguration.Application.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "backup" to backup.toYamlValue(),
    "exchange" to exchange.toYamlValue(),
    "flow" to flow.toYamlValue(),
    "inactivityLimit" to inactivityLimit.toYamlValue(),
    "password" to password.toYamlValue(),
    "trash" to trash.toYamlValue(),
    "yolk" to yolk.toYamlValue(),
)

internal fun ReadableConfiguration.Backup.toYamlValue(): Map<String, Any?> = linkedMapOf(
    LOCATION to location,
    NUMBER_OF_BACKUPS to numberOfBackups,
    CONFIGURATION to configuration.toYamlValue(),
    PASSWORD_TREE to passwordTree.toYamlValue(),
    KEY_STORE to keyStore.toYamlValue(),
)

internal fun ReadableConfiguration.BackupSettings.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
    LOCATION to location,
    NUMBER_OF_BACKUPS to numberOfBackups,
)

internal fun ReadableConfiguration.Exchange.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "promptOnExportFile" to promptOnExportFile,
)

internal fun ReadableConfiguration.Flow.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "loginProteinSlot" to loginProteinSlot,
    "globalHotkey" to globalHotkey.toYamlValue(),
)

internal fun ReadableConfiguration.GlobalHotkey.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
    "key" to key,
    "backend" to backend.configurationValue,
)

internal fun ReadableConfiguration.InactivityLimit.toYamlValue(): Map<String, Any?> = linkedMapOf(
    ENABLED to enabled,
    "limitInMinutes" to limitInMinutes,
)

internal fun ReadableConfiguration.Password.toYamlValue(): Map<String, Any?> = linkedMapOf(
    LENGTH to length,
    "specialCharacters" to specialCharacters,
    "promptOnRemoval" to promptOnRemoval,
    "customPasswordConfigurations" to customPasswordConfigurations.map { it.toYamlValue() },
)

internal fun ReadableConfiguration.Trash.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "retentionDays" to retentionDays,
)

internal fun ReadableConfiguration.CustomPasswordConfiguration.toYamlValue(): Map<String, Any?> = linkedMapOf(
    NAME to name,
    LENGTH to length,
    "hasNumbers" to hasNumbers,
    "hasLowercaseLetters" to hasLowercaseLetters,
    "hasUppercaseLetters" to hasUppercaseLetters,
    "hasSpecialCharacters" to hasSpecialCharacters,
    "unusedSpecialCharacters" to unusedSpecialCharacters,
)

internal fun ReadableConfiguration.Yolk.toYamlValue(): Map<String, Any?> = linkedMapOf(
    "algorithm" to algorithm,
    "copyToClipboard" to copyToClipboard,
    "digits" to digits,
    "periodSeconds" to periodSeconds,
)
