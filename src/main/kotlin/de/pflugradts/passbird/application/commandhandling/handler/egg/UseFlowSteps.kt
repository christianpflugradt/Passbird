package de.pflugradts.passbird.application.commandhandling.handler.egg

import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.service.password.PasswordService
import de.pflugradts.passbird.domain.service.password.PasswordService.EggNotExistsAction.CREATE_ENTRY_NOT_EXISTS_EVENT
import de.pflugradts.passbird.domain.service.password.YolkView

class UseFlowSteps(
    private val configuration: ReadableConfiguration,
    private val passwordService: PasswordService,
) {
    fun forEgg(eggId: Shell): List<Step>? = if (passwordService.eggExists(eggId, CREATE_ENTRY_NOT_EXISTS_EVENT)) {
        buildList {
            val loginStructure = passwordService.viewProteinStructure(eggId, slotAt(configuration.application.flow.loginProteinSlot))
            if (loginStructure.isPresent && loginStructure.get().isNotEmpty) {
                add(Step.Copy("Login", loginStructure.get().copy()))
            }
            val password = passwordService.viewPassword(eggId).orNull()
            if (password != null) {
                add(Step.Copy("Password", password.copy()))
            }
            passwordService.viewYolk(eggId).orNull()?.let { add(Step.Yolk(it)) }
        }
    } else {
        null
    }

    sealed interface Step {
        data class Copy(val label: String, val secret: Shell) : Step
        data class Yolk(val yolkView: YolkView) : Step
    }
}
