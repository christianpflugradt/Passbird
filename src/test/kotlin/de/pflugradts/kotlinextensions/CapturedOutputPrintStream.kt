package de.pflugradts.kotlinextensions

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PrintStream

class CapturedOutputPrintStream private constructor(
    private val baos: ByteArrayOutputStream,
    private val target: Target,
) {
    private enum class Target { SYSERR, SYSOUT }
    private var closed = false
    val capture get() = String(baos.toByteArray())
    fun <R> during(block: () -> R): R {
        check(!closed) { "stream has already been captured" }
        closed = true
        return PrintStream(baos).use { stream ->
            when (target) {
                Target.SYSERR -> System.setErr(stream)
                Target.SYSOUT -> System.setOut(stream)
            }
            block()
        }
    }

    companion object {
        fun captureSystemErr() = CapturedOutputPrintStream(ByteArrayOutputStream(), Target.SYSERR)
        fun captureSystemOut() = CapturedOutputPrintStream(ByteArrayOutputStream(), Target.SYSOUT)
        fun <R> mockSystemInWith(string: String, block: () -> R) = ByteArrayInputStream(string.toByteArray()).use { value ->
            System.setIn(value)
            block()
        }
    }
}
