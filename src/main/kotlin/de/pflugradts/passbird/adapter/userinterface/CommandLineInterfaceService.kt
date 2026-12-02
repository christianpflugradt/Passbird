package de.pflugradts.passbird.adapter.userinterface
import de.pflugradts.passbird.application.SecureInputUnavailableException
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.process.inactivity.InactivityTerminationSignal
import de.pflugradts.passbird.domain.model.shell.PlainShell.Companion.plainShellOf
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting

class CommandLineInterfaceService(
    private val terminalInputGateway: TerminalInputGateway,
    private val configuration: ReadableConfiguration,
    inactivityTerminationSignal: InactivityTerminationSignal,
) : UserInterfaceAdapterPort {
    private val escapeCodesEnabled: Boolean get() = configuration.adapter.userInterface.ansiEscapeCodes.enabled
    private val audibleBell: Boolean get() = configuration.adapter.userInterface.audibleBell
    private val inputReader = TerminalInputReader(terminalInputGateway, inactivityTerminationSignal)
    private var ephemeralLineLength = 0

    constructor(
        terminalInputGateway: TerminalInputGateway,
        configuration: ReadableConfiguration,
    ) : this(terminalInputGateway, configuration, InactivityTerminationSignal())
    override fun receive(vararg output: Output) = output.forEach { sendWithoutLineBreak(it) }.run { inputReader.receivePlain() }
    override fun receiveSecurely(output: Output): Input {
        sendWithoutLineBreak(output)
        return when {
            !configuration.adapter.userInterface.secureInput -> inputReader.receivePlain()
            terminalInputGateway.isConsoleAvailable -> inputReader.readPasswordFromConsole().toInput()
            else -> throw SecureInputUnavailableException()
        }
    }

    override fun receiveLineBreakWithin(milliseconds: Long): Boolean = inputReader.receiveLineBreakWithin(milliseconds)

    override fun receiveNextActionWithin(key: Char, milliseconds: Long): Boolean = inputReader.receiveNextActionWithin(key, milliseconds)

    override fun send(vararg output: Output) {
        send(output.asList())
    }

    override fun send(outputs: List<Output>) {
        outputs.forEach { sendWithoutLineBreak(it) }
        sendChar('\n')
    }

    override fun startEphemeralLine(output: Output) {
        ephemeralLineLength = renderWithoutLineBreak(output)
    }

    override fun updateEphemeralLine(output: Output) {
        sendChar('\r')
        val nextLength = renderWithoutLineBreak(output)
        if (nextLength < ephemeralLineLength) {
            repeat(ephemeralLineLength - nextLength) { sendChar(' ') }
            sendChar('\r')
            renderWithoutLineBreak(output)
        }
        ephemeralLineLength = nextLength
    }

    override fun finishEphemeralLine() {
        ephemeralLineLength = 0
        sendChar('\n')
    }

    private fun sendWithoutLineBreak(vararg output: Output) = output.forEach {
        renderOutput(it)
    }

    private fun renderWithoutLineBreak(output: Output): Int = renderOutput(output)

    private fun renderOutput(output: Output): Int {
        var renderedLength = 0
        output.formatting?.also { formatting -> if (escapeCodesEnabled) beginEscape(formatting) }
        val renderedShell = output.shell.copy()
        try {
            for (index in 0 until renderedShell.size) {
                sendChar(renderedShell.getChar(index))
                renderedLength++
            }
        } finally {
            renderedShell.scramble()
        }
        output.formatting?.also { if (escapeCodesEnabled) endEscape() }
        output.formatting?.let { formatting -> if (formatting == OutputFormatting.OPERATION_ABORTED) warningSound() }
        return renderedLength
    }

    private fun CharArray.toInput(): Input = try {
        inputOf(plainShellOf(this).toShell())
    } finally {
        fill(Char.MIN_VALUE)
    }
    private fun sendChar(chr: Char) = System.out.print(chr)
    override fun warningSound() {
        if (audibleBell) sendChar('\u0007')
    }
}
