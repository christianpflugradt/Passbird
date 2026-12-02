package de.pflugradts.passbird.application.configuration

import de.pflugradts.passbird.application.GlobalHotkeyBackend

internal fun ConfigurationNode.toApplication() = Configuration.Application(
    backup = nested("backup")?.toBackup() ?: Configuration.Backup(),
    exchange = nested("exchange")?.toExchange() ?: Configuration.Exchange(),
    flow = nested("flow")?.toFlow() ?: Configuration.Flow(),
    inactivityLimit = nested("inactivityLimit")?.toInactivityLimit() ?: Configuration.InactivityLimit(),
    password = nested("password")?.toPassword() ?: Configuration.Password(),
    trash = nested("trash")?.toTrash() ?: Configuration.Trash(),
    yolk = nested("yolk")?.toYolk() ?: Configuration.Yolk(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toBackup() = Configuration.Backup(
    location = string(LOCATION) ?: Configuration.Backup().location,
    numberOfBackups = int(NUMBER_OF_BACKUPS) ?: Configuration.Backup().numberOfBackups,
    configuration = nested(CONFIGURATION)?.toBackupSettings() ?: Configuration.BackupSettings(),
    passwordTree = nested(PASSWORD_TREE)?.toBackupSettings() ?: Configuration.BackupSettings(),
    keyStore = nested(KEY_STORE)?.toBackupSettings() ?: Configuration.BackupSettings(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toBackupSettings() = Configuration.BackupSettings(
    enabled = boolean(ENABLED) ?: Configuration.BackupSettings().enabled,
    location = nullableString(LOCATION),
    numberOfBackups = nullableInt(NUMBER_OF_BACKUPS),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toExchange() = Configuration.Exchange(
    promptOnExportFile = boolean("promptOnExportFile") ?: Configuration.Exchange().promptOnExportFile,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toFlow() = Configuration.Flow(
    loginProteinSlot = int("loginProteinSlot") ?: Configuration.Flow().loginProteinSlot,
    globalHotkey = nested("globalHotkey")?.toGlobalHotkey() ?: Configuration.GlobalHotkey(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toGlobalHotkey() = Configuration.GlobalHotkey(
    enabled = boolean(ENABLED) ?: Configuration.GlobalHotkey().enabled,
    key = string("key") ?: Configuration.GlobalHotkey().key,
    backend = nullableString("backend")
        ?.let { GlobalHotkeyBackend.fromConfiguration(it) ?: throw IllegalArgumentException("Global hotkey backend is invalid") }
        ?: Configuration.GlobalHotkey().backend,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toInactivityLimit() = Configuration.InactivityLimit(
    enabled = boolean(ENABLED) ?: Configuration.InactivityLimit().enabled,
    limitInMinutes = int("limitInMinutes") ?: Configuration.InactivityLimit().limitInMinutes,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toPassword() = Configuration.Password(
    length = int(LENGTH) ?: Configuration.Password().length,
    specialCharacters = boolean("specialCharacters") ?: Configuration.Password().specialCharacters,
    promptOnRemoval = boolean("promptOnRemoval") ?: Configuration.Password().promptOnRemoval,
    customPasswordConfigurations = list("customPasswordConfigurations")?.mapIndexed { index, item ->
        item.toNode("$path.customPasswordConfigurations[$index]").toCustomPasswordConfiguration()
    }.orEmpty(),
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toTrash() = Configuration.Trash(
    retentionDays = int("retentionDays") ?: Configuration.Trash().retentionDays,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toCustomPasswordConfiguration() = Configuration.CustomPasswordConfiguration(
    name = string(NAME) ?: Configuration.CustomPasswordConfiguration().name,
    length = int(LENGTH) ?: Configuration.CustomPasswordConfiguration().length,
    hasNumbers = boolean("hasNumbers") ?: Configuration.CustomPasswordConfiguration().hasNumbers,
    hasLowercaseLetters = boolean("hasLowercaseLetters") ?: Configuration.CustomPasswordConfiguration().hasLowercaseLetters,
    hasUppercaseLetters = boolean("hasUppercaseLetters") ?: Configuration.CustomPasswordConfiguration().hasUppercaseLetters,
    hasSpecialCharacters = boolean("hasSpecialCharacters") ?: Configuration.CustomPasswordConfiguration().hasSpecialCharacters,
    unusedSpecialCharacters = string("unusedSpecialCharacters") ?: Configuration.CustomPasswordConfiguration().unusedSpecialCharacters,
).also { ensureFullyConsumed() }

internal fun ConfigurationNode.toYolk() = Configuration.Yolk(
    algorithm = string("algorithm") ?: Configuration.Yolk().algorithm,
    copyToClipboard = boolean("copyToClipboard") ?: Configuration.Yolk().copyToClipboard,
    digits = int("digits") ?: Configuration.Yolk().digits,
    periodSeconds = int("periodSeconds") ?: Configuration.Yolk().periodSeconds,
).also { ensureFullyConsumed() }
