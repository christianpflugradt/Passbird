package de.pflugradts.passbird.adapter.userinterface

import de.pflugradts.passbird.application.InactivityTerminationRequestedException
import de.pflugradts.passbird.application.StdinTerminationRequestedException
import de.pflugradts.passbird.application.process.inactivity.InactivityTerminationSignal
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Input.Companion.inputOf
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val INPUT_POLL_INTERVAL_IN_MILLIS = 50L
private val STDIN_EOF = Char.MAX_VALUE

internal class TerminalInputReader(
    private val terminalInputGateway: TerminalInputGateway,
    private val inactivityTerminationSignal: InactivityTerminationSignal,
) {
    private val inputReaderExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "passbird-input-reader").apply { isDaemon = true }
    }
    private var visibleStdinReadTask: Future<Char>? = null
    private val nextActionBuffer = StringBuilder()

    fun receivePlain(): Input {
        val bytes = ArrayList<Byte>()
        while (true) {
            val next = readCharFromVisibleStdin()
            if (isEndOfInput(next)) {
                return bytes.toInputOrThrow()
            }
            if (isLinebreak(next)) {
                return inputOf(shellOf(bytes))
            }
            if (!isCarriageReturn(next)) bytes.add(next.code.toByte())
        }
    }
    private fun stdin(): Char = terminalInputGateway.readCharFromStdin()
    private fun isLinebreak(chr: Char) = chr == '\n'
    private fun isCarriageReturn(chr: Char) = chr == '\r'
    private fun isEndOfInput(chr: Char) = chr == STDIN_EOF
    private fun readCharFromVisibleStdin(): Char {
        val readTask = visibleStdinReadTask ?: inputReaderExecutor.submit<Char> {
            runCatching(::stdin).getOrDefault(STDIN_EOF)
        }.also { visibleStdinReadTask = it }
        while (true) {
            if (inactivityTerminationSignal.isRequested()) {
                throw InactivityTerminationRequestedException()
            }
            try {
                return readTask.get(INPUT_POLL_INTERVAL_IN_MILLIS, TimeUnit.MILLISECONDS).also {
                    visibleStdinReadTask = null
                }
            } catch (ex: ExecutionException) {
                visibleStdinReadTask = null
                throw ex.cause ?: ex
            } catch (_: TimeoutException) {
                continue
            }
        }
    }
    fun readPasswordFromConsole(): CharArray = readWithInactivityCheck { terminalInputGateway.readPasswordFromConsole() }
    private fun throwIfInactivityTerminationRequested() {
        if (inactivityTerminationSignal.isRequested()) {
            throw InactivityTerminationRequestedException()
        }
    }
    private fun <T> readWithInactivityCheck(read: () -> T): T {
        throwIfInactivityTerminationRequested()
        val readTask = inputReaderExecutor.submit<T> { read() }
        while (true) {
            try {
                return readTask.get(INPUT_POLL_INTERVAL_IN_MILLIS, TimeUnit.MILLISECONDS)
            } catch (ex: ExecutionException) {
                throw ex.cause ?: ex
            } catch (_: TimeoutException) {
                if (inactivityTerminationSignal.isRequested()) {
                    readTask.cancel(true)
                }
                throwIfInactivityTerminationRequested()
            }
        }
    }
    private fun List<Byte>.toInputOrThrow(): Input = takeIf { it.isNotEmpty() }?.let { inputOf(shellOf(it)) }
        ?: throw StdinTerminationRequestedException()

    fun receiveLineBreakWithin(milliseconds: Long): Boolean = receiveNextActionWithin(emptySet(), milliseconds)

    fun receiveNextActionWithin(key: Char, milliseconds: Long): Boolean =
        receiveNextActionWithin(expectedNextActionSequences(key), milliseconds)

    private fun receiveNextActionWithin(expectedSequences: Set<String>, milliseconds: Long): Boolean {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(milliseconds)
        var nextActionReceived: Boolean? = null
        while (nextActionReceived == null) {
            nextActionReceived = pollNextAction(expectedSequences, deadline)
        }
        return nextActionReceived
    }

    private fun pollNextAction(expectedSequences: Set<String>, deadline: Long): Boolean? {
        throwIfInactivityTerminationRequested()
        val remainingNanos = deadline - System.nanoTime()
        val next = if (remainingNanos <= 0L) {
            null
        } else {
            readCharFromVisibleStdinWithin(TimeUnit.NANOSECONDS.toMillis(remainingNanos).coerceAtLeast(1L))
        }
        return when {
            next == null -> {
                false
            }

            isEndOfInput(next) || isLinebreak(next) || isCarriageReturn(next) -> {
                nextActionBuffer.clear()
                true
            }

            expectedSequences.isEmpty() -> {
                null
            }

            else -> {
                nextActionBuffer.append(next)
                if (expectedSequences.any { nextActionBuffer.endsWith(it) }) {
                    nextActionBuffer.clear()
                    true
                } else {
                    trimNextActionBuffer(expectedSequences)
                    null
                }
            }
        }
    }

    private fun readCharFromVisibleStdinWithin(timeoutInMillis: Long): Char? {
        val readTask = visibleStdinReadTask ?: inputReaderExecutor.submit<Char> {
            runCatching(::stdin).getOrDefault(STDIN_EOF)
        }.also { visibleStdinReadTask = it }
        return try {
            readTask.get(timeoutInMillis, TimeUnit.MILLISECONDS).also { visibleStdinReadTask = null }
        } catch (ex: ExecutionException) {
            visibleStdinReadTask = null
            throw ex.cause ?: ex
        } catch (_: TimeoutException) {
            null
        }
    }
    private fun expectedNextActionSequences(key: Char) = setOf(
        "\u001b[${key.lowercaseChar().code};6u",
        "\u001b[${key.uppercaseChar().code};6u",
    )
    private fun trimNextActionBuffer(expectedSequences: Set<String>) {
        val buffer = nextActionBuffer.toString()
        val suffix = buffer.suffixMatchingAnyPrefixOf(expectedSequences)
        nextActionBuffer.clear()
        nextActionBuffer.append(suffix)
    }

    private fun StringBuilder.endsWith(suffix: String): Boolean = length >= suffix.length && substring(length - suffix.length) == suffix

    private fun String.suffixMatchingAnyPrefixOf(expectedSequences: Set<String>): String = prefixesOf(expectedSequences)
        .filter { endsWith(it) }
        .maxByOrNull(String::length)
        .orEmpty()

    private fun prefixesOf(expectedSequences: Set<String>) = expectedSequences
        .flatMap { sequence -> (1..sequence.length).map(sequence::take) }
        .toSet()
}
