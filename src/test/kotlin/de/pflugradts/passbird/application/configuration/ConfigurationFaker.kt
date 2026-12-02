package de.pflugradts.passbird.application.configuration

import de.pflugradts.passbird.application.GlobalHotkeyBackend
import de.pflugradts.passbird.application.configuration.Configuration.AnsiEscapeCodes
import de.pflugradts.passbird.application.configuration.Configuration.Clipboard
import de.pflugradts.passbird.application.configuration.Configuration.ClipboardNativeTooling
import de.pflugradts.passbird.application.configuration.Configuration.ClipboardReset
import de.pflugradts.passbird.application.configuration.Configuration.ProteinTemplate
import de.pflugradts.passbird.application.configuration.Configuration.UserInterface
import io.mockk.every
import io.mockk.mockk

fun fakeConfiguration(
    instance: Configuration,
    withAnsiEscapeCodesEnabled: Boolean = false,
    withAudibleBellEnabled: Boolean = false,
    withClipboardNativeToolingEnabled: Boolean = true,
    withClipboardResetDelaySeconds: Int = 0,
    withClipboardResetEnabled: Boolean = false,
    withConfigurationTemplate: Boolean = false,
    withKeyStoreLocation: String = "",
    withPasswordTreeLocation: String = "",
    withPromptOnRemoval: Boolean = false,
    withPromptOnExportFile: Boolean = false,
    withFlowGlobalHotkeyEnabled: Boolean = true,
    withFlowGlobalHotkeyKey: String = "P",
    withFlowGlobalHotkeyBackend: GlobalHotkeyBackend = GlobalHotkeyBackend.AUTO,
    withLoginProteinSlot: Int = 0,
    withTrashRetentionDays: Int = 365,
    withYolkAlgorithm: String = "SHA1",
    withYolkCopyToClipboard: Boolean = true,
    withYolkDigits: Int = 6,
    withYolkPeriodSeconds: Int = 30,
    withSpecialCharacters: Boolean = true,
    withPasswordLength: Int = 20,
    withCustomPasswordConfigurations: List<Configuration.CustomPasswordConfiguration> = emptyList(),
    withSecureInputEnabled: Boolean = true,
    withSecureProteinInputEnabled: Boolean = true,
    withPromptForProteinStructureInputToggle: Boolean = false,
    withProteinTemplates: List<ProteinTemplate> = emptyList(),
    withInactivityTimeLimit: Int = 0,
    withVerifyChecksum: Boolean = true,
    withVerifySignature: Boolean = true,
    withEggIdMemoryEnabled: Boolean = false,
    withEggIdMemoryPersisted: Boolean = false,
    withEggIdMemoryUpdateOnFavoriteUse: Boolean = true,
) {
    every { instance.adapter } returns fakeAdapter(
        withAnsiEscapeCodesEnabled = withAnsiEscapeCodesEnabled,
        withAudibleBellEnabled = withAudibleBellEnabled,
        withClipboardNativeToolingEnabled = withClipboardNativeToolingEnabled,
        withClipboardResetDelaySeconds = withClipboardResetDelaySeconds,
        withClipboardResetEnabled = withClipboardResetEnabled,
        withKeyStoreLocation = withKeyStoreLocation,
        withPasswordTreeLocation = withPasswordTreeLocation,
        withSecureInputEnabled = withSecureInputEnabled,
        withVerifyChecksum = withVerifyChecksum,
        withVerifySignature = withVerifySignature,
    )
    every { instance.application } returns fakeApplication(
        withPromptOnRemoval = withPromptOnRemoval,
        withPromptOnExportFile = withPromptOnExportFile,
        withFlowGlobalHotkeyEnabled = withFlowGlobalHotkeyEnabled,
        withFlowGlobalHotkeyKey = withFlowGlobalHotkeyKey,
        withFlowGlobalHotkeyBackend = withFlowGlobalHotkeyBackend,
        withLoginProteinSlot = withLoginProteinSlot,
        withTrashRetentionDays = withTrashRetentionDays,
        withYolkAlgorithm = withYolkAlgorithm,
        withYolkCopyToClipboard = withYolkCopyToClipboard,
        withYolkDigits = withYolkDigits,
        withYolkPeriodSeconds = withYolkPeriodSeconds,
        withSpecialCharacters = withSpecialCharacters,
        withPasswordLength = withPasswordLength,
        withCustomPasswordConfigurations = withCustomPasswordConfigurations,
        withInactivityTimeLimit = withInactivityTimeLimit,
    )
    every { instance.domain } returns fakeDomain(
        withSecureProteinInputEnabled = withSecureProteinInputEnabled,
        withPromptForProteinStructureInputToggle = withPromptForProteinStructureInputToggle,
        withProteinTemplates = withProteinTemplates,
        withEggIdMemoryEnabled = withEggIdMemoryEnabled,
        withEggIdMemoryPersisted = withEggIdMemoryPersisted,
        withEggIdMemoryUpdateOnFavoriteUse = withEggIdMemoryUpdateOnFavoriteUse,
    )
    every { instance.template } returns withConfigurationTemplate
    every { instance.parsePasswordRequirements() } answers { callOriginal() }
}

private fun fakeAdapter(
    withAnsiEscapeCodesEnabled: Boolean,
    withAudibleBellEnabled: Boolean,
    withClipboardNativeToolingEnabled: Boolean,
    withClipboardResetDelaySeconds: Int,
    withClipboardResetEnabled: Boolean,
    withKeyStoreLocation: String,
    withPasswordTreeLocation: String,
    withSecureInputEnabled: Boolean,
    withVerifyChecksum: Boolean,
    withVerifySignature: Boolean,
): Configuration.Adapter {
    val clipboardNativeTooling = mockk<ClipboardNativeTooling>()
    every { clipboardNativeTooling.enabled } returns withClipboardNativeToolingEnabled
    val clipboardReset = mockk<ClipboardReset>()
    every { clipboardReset.enabled } returns withClipboardResetEnabled
    every { clipboardReset.delaySeconds } returns withClipboardResetDelaySeconds
    val clipboard = mockk<Clipboard>()
    every { clipboard.nativeTooling } returns clipboardNativeTooling
    every { clipboard.reset } returns clipboardReset
    val ansiEscapeCodes = mockk<AnsiEscapeCodes>()
    every { ansiEscapeCodes.enabled } returns withAnsiEscapeCodesEnabled
    val userInterface = mockk<UserInterface>()
    every { userInterface.secureInput } returns withSecureInputEnabled
    every { userInterface.ansiEscapeCodes } returns ansiEscapeCodes
    every { userInterface.audibleBell } returns withAudibleBellEnabled
    val keyStore = mockk<Configuration.KeyStore>()
    every { keyStore.location } returns withKeyStoreLocation
    val passwordTree = mockk<Configuration.PasswordTree>()
    every { passwordTree.location } returns withPasswordTreeLocation
    every { passwordTree.verifyChecksum } returns withVerifyChecksum
    every { passwordTree.verifySignature } returns withVerifySignature
    return mockk<Configuration.Adapter>().also { value ->
        every { value.clipboard } returns clipboard
        every { value.userInterface } returns userInterface
        every { value.keyStore } returns keyStore
        every { value.passwordTree } returns passwordTree
    }
}

private fun fakeApplication(
    withPromptOnRemoval: Boolean,
    withPromptOnExportFile: Boolean,
    withFlowGlobalHotkeyEnabled: Boolean,
    withFlowGlobalHotkeyKey: String,
    withFlowGlobalHotkeyBackend: GlobalHotkeyBackend,
    withLoginProteinSlot: Int,
    withTrashRetentionDays: Int,
    withYolkAlgorithm: String,
    withYolkCopyToClipboard: Boolean,
    withYolkDigits: Int,
    withYolkPeriodSeconds: Int,
    withSpecialCharacters: Boolean,
    withPasswordLength: Int,
    withCustomPasswordConfigurations: List<Configuration.CustomPasswordConfiguration>,
    withInactivityTimeLimit: Int,
): Configuration.Application {
    val exchange = mockk<Configuration.Exchange>()
    every { exchange.promptOnExportFile } returns withPromptOnExportFile
    val globalHotkey = mockk<Configuration.GlobalHotkey>()
    every { globalHotkey.enabled } returns withFlowGlobalHotkeyEnabled
    every { globalHotkey.key } returns withFlowGlobalHotkeyKey
    every { globalHotkey.backend } returns withFlowGlobalHotkeyBackend
    val flow = mockk<Configuration.Flow>()
    every { flow.loginProteinSlot } returns withLoginProteinSlot
    every { flow.globalHotkey } returns globalHotkey
    val inactivityLimit = mockk<Configuration.InactivityLimit>()
    every { inactivityLimit.enabled } returns (withInactivityTimeLimit > 0)
    every { inactivityLimit.limitInMinutes } returns withInactivityTimeLimit
    val password = mockk<Configuration.Password>()
    every { password.promptOnRemoval } returns withPromptOnRemoval
    every { password.specialCharacters } returns withSpecialCharacters
    every { password.length } returns withPasswordLength
    every { password.customPasswordConfigurations } returns withCustomPasswordConfigurations
    val trash = mockk<Configuration.Trash>()
    every { trash.retentionDays } returns withTrashRetentionDays
    val yolk = mockk<Configuration.Yolk>()
    every { yolk.algorithm } returns withYolkAlgorithm
    every { yolk.copyToClipboard } returns withYolkCopyToClipboard
    every { yolk.digits } returns withYolkDigits
    every { yolk.periodSeconds } returns withYolkPeriodSeconds
    return mockk<Configuration.Application>().also { value ->
        every { value.exchange } returns exchange
        every { value.flow } returns flow
        every { value.inactivityLimit } returns inactivityLimit
        every { value.password } returns password
        every { value.trash } returns trash
        every { value.yolk } returns yolk
    }
}

private fun fakeDomain(
    withSecureProteinInputEnabled: Boolean,
    withPromptForProteinStructureInputToggle: Boolean,
    withProteinTemplates: List<ProteinTemplate>,
    withEggIdMemoryEnabled: Boolean,
    withEggIdMemoryPersisted: Boolean,
    withEggIdMemoryUpdateOnFavoriteUse: Boolean,
): Configuration.Domain {
    val protein = mockk<Configuration.Protein>()
    every { protein.secureProteinStructureInput } returns withSecureProteinInputEnabled
    every { protein.promptForProteinStructureInputToggle } returns withPromptForProteinStructureInputToggle
    every { protein.templates } returns withProteinTemplates
    val eggIdMemory = mockk<Configuration.EggIdMemory>()
    every { eggIdMemory.enabled } returns withEggIdMemoryEnabled
    every { eggIdMemory.persisted } returns withEggIdMemoryPersisted
    every { eggIdMemory.updateOnFavoriteUse } returns withEggIdMemoryUpdateOnFavoriteUse
    return mockk<Configuration.Domain>().also { value ->
        every { value.protein } returns protein
        every { value.eggIdMemory } returns eggIdMemory
    }
}
