package de.pflugradts.passbird.application.commandhandling.factory

import de.pflugradts.passbird.application.commandhandling.CommandVariant
import de.pflugradts.passbird.application.commandhandling.command.NullCommand
import de.pflugradts.passbird.application.commandhandling.command.base.Command
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.slot.Slot.Companion.slotAt
import de.pflugradts.passbird.domain.model.transfer.Input

abstract class SpecialCommandFactory {
    fun constructFromInput(input: Input): Command {
        require(input.command.size <= MAX_COMMAND_SIZE) { "Command parameter not supported: ${input.command.slice(2).asString()}" }
        return internalConstruct(input) ?: NullCommand()
    }
    protected abstract fun internalConstruct(input: Input): Command?
    companion object {
        protected const val SIZE_THREE = 3

        @JvmStatic
        protected val MAX_COMMAND_SIZE = SIZE_THREE

        @JvmStatic
        protected fun Input.hasNoData() = data.isEmpty

        @JvmStatic
        protected fun Input.hasData() = data.isNotEmpty

        @JvmStatic
        protected fun Shell.size1() = size == 1

        @JvmStatic
        protected fun Shell.size2() = size == 2

        @JvmStatic
        protected fun Shell.size3() = size == SIZE_THREE

        @JvmStatic
        protected fun Shell.isSlotted() = hasDigitAt(1) || hasDigitAt(2)

        @JvmStatic
        protected fun Shell.getSlot() = if (hasDigitAt(1)) slotAt(getChar(1)) else slotAt(getChar(2))

        private fun Shell.hasDigitAt(index: Int) = size > index && getChar(index).isDigit()

        @JvmStatic
        protected fun Shell.isAddVariant() = getChar(1) == CommandVariant.ADD.value

        @JvmStatic
        protected fun Shell.isDiscardVariant() = getChar(1) == CommandVariant.DISCARD.value

        @JvmStatic
        protected fun Shell.isInfoVariant() = getChar(1) == CommandVariant.INFO.value

        @JvmStatic
        protected fun Shell.isMoveVariant() = getChar(1) == CommandVariant.MOVE.value

        @JvmStatic
        protected fun Shell.isShowAllVariant() = getChar(1) == CommandVariant.SHOW_ALL.value
    }
}
