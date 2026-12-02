package de.pflugradts.passbird.adapter.userinterface

import de.pflugradts.passbird.domain.model.transfer.OutputFormatting
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.DEFAULT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.ERROR_MESSAGE
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.EVENT_HANDLED
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.HIGHLIGHT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.NEST
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.SPECIAL

private const val COLOR_CODE_DEFAULT = 231
private const val COLOR_CODE_SPECIAL = 220
private const val COLOR_CODE_OPERATION_ABORTED = 208
private const val COLOR_CODE_ERROR_MESSAGE = 196
private const val COLOR_CODE_HIGHLIGHT = 207
private const val COLOR_CODE_NEST = 39
private const val COLOR_CODE_EVENT_HANDLED = 118

private fun mapColorCode(outputFormatting: OutputFormatting) = when (outputFormatting) {
    DEFAULT -> COLOR_CODE_DEFAULT
    SPECIAL -> COLOR_CODE_SPECIAL
    OPERATION_ABORTED -> COLOR_CODE_OPERATION_ABORTED
    ERROR_MESSAGE -> COLOR_CODE_ERROR_MESSAGE
    HIGHLIGHT -> COLOR_CODE_HIGHLIGHT
    NEST -> COLOR_CODE_NEST
    EVENT_HANDLED -> COLOR_CODE_EVENT_HANDLED
}
fun beginEscape(outputFormatting: OutputFormatting) {
    System.out.print("\u001B[38;5;${mapColorCode(outputFormatting)}m")
}
fun endEscape() {
    System.out.print("\u001B[0m")
}
