package de.pflugradts.passbird.adapter.clipboard

import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.IOException
import java.nio.charset.StandardCharsets.UTF_8

private val WL_PASTE = listOf("wl-paste", "--no-newline")
private val XCLIP = listOf("xclip", "-selection", "clipboard")
private val XSEL = listOf("xsel", "--clipboard")
private val X11_PASTE = listOf(XCLIP + "-o", XSEL + "--output")

class ClipboardGateway(
    private val nativeClipboardGateway: NativeClipboardGateway = NativeClipboardGateway(),
    private val awtClipboardGateway: AwtClipboardGateway = AwtClipboardGateway(),
) {
    fun copy(text: String, nativeToolingEnabled: Boolean) {
        if (nativeToolingEnabled) {
            runCatching { nativeClipboardGateway.copy(text) }.onSuccess { return }
        }
        awtClipboardGateway.copy(text)
    }

    fun read(nativeToolingEnabled: Boolean): String? {
        if (nativeToolingEnabled) {
            runCatching { nativeClipboardGateway.read() }.onSuccess { return it }
        }
        return runCatching { awtClipboardGateway.read() }.getOrNull()
    }
}

class NativeClipboardGateway(
    private val clipboardCommandLauncher: ClipboardCommandLauncher = ClipboardCommandLauncher(),
    private val environmentGateway: EnvironmentGateway = EnvironmentGateway(),
    private val operatingSystemGateway: OperatingSystemGateway = OperatingSystemGateway(),
) {
    fun copy(text: String) {
        val commands = commandsFor(operatingSystemGateway.current())
        var lastFailure: Exception? = null
        for (command in commands) {
            val result = runCatching { clipboardCommandLauncher.copy(command, text) }
            if (result.isSuccess) {
                return
            }
            lastFailure = checkNotNull(result.exceptionOrNull()) as Exception
        }
        if (lastFailure != null) {
            throw lastFailure
        }
        error("No native clipboard utility available")
    }

    fun read(): String {
        var lastFailure: Exception? = null
        for (command in readCommandsFor(operatingSystemGateway.current())) {
            val result = runCatching { clipboardCommandLauncher.read(command) }
            if (result.isSuccess) {
                return checkNotNull(result.getOrNull())
            }
            lastFailure = checkNotNull(result.exceptionOrNull()) as Exception
        }
        throw lastFailure ?: error("No native clipboard utility available")
    }

    private fun readCommandsFor(operatingSystem: OperatingSystem): List<List<String>> = when (operatingSystem) {
        OperatingSystem.MAC_OS -> listOf(listOf("pbpaste"))

        OperatingSystem.WINDOWS -> listOf(listOf("powershell", "-NoProfile", "-Command", "Get-Clipboard -Raw"))

        OperatingSystem.LINUX -> buildList {
            if (!environmentGateway.value("WAYLAND_DISPLAY").isNullOrBlank()) add(WL_PASTE)
            if (!environmentGateway.value("DISPLAY").isNullOrBlank()) addAll(X11_PASTE)
            if (isEmpty()) {
                add(WL_PASTE)
                addAll(X11_PASTE)
            }
        }

        OperatingSystem.UNKNOWN -> emptyList()
    }

    private fun commandsFor(operatingSystem: OperatingSystem): List<List<String>> = when (operatingSystem) {
        OperatingSystem.MAC_OS -> listOf(listOf("pbcopy"))

        OperatingSystem.WINDOWS -> listOf(listOf("cmd", "/c", "clip"))

        OperatingSystem.LINUX -> buildList {
            if (!environmentGateway.value("WAYLAND_DISPLAY").isNullOrBlank()) {
                add(listOf("wl-copy"))
            }
            if (!environmentGateway.value("DISPLAY").isNullOrBlank()) {
                add(XCLIP)
                add(XSEL + "--input")
            }
            if (isEmpty()) {
                add(listOf("wl-copy"))
                add(XCLIP)
                add(XSEL + "--input")
            }
        }

        OperatingSystem.UNKNOWN -> emptyList()
    }
}

class ClipboardCommandLauncher {
    fun copy(command: List<String>, text: String) {
        val process = ProcessBuilder(command).start()
        process.outputStream.use { it.write(text.toByteArray(UTF_8)) }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val error = process.errorStream.bufferedReader(UTF_8).use { it.readText().trim() }
            throw IOException(error.ifBlank { "Clipboard command exited with status $exitCode" })
        }
    }

    fun read(command: List<String>): String {
        val process = ProcessBuilder(command).start()
        process.outputStream.close()
        val content = process.inputStream.use { String(it.readBytes(), UTF_8) }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val error = process.errorStream.bufferedReader(UTF_8).use { it.readText().trim() }
            throw IOException(error.ifBlank { "Clipboard command exited with status $exitCode" })
        }
        return content
    }
}

class AwtClipboardGateway {
    fun read(): String = Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as String

    fun copy(text: String): Unit = StringSelection(text).let { Toolkit.getDefaultToolkit().systemClipboard.setContents(it, it) }
}

class EnvironmentGateway {
    fun value(name: String): String? = System.getenv(name)
}

class OperatingSystemGateway {
    fun current(): OperatingSystem {
        val operatingSystem = System.getProperty("os.name").lowercase()
        return when {
            operatingSystem.contains("windows") -> OperatingSystem.WINDOWS
            operatingSystem.contains("mac") || operatingSystem.contains("darwin") -> OperatingSystem.MAC_OS
            operatingSystem.contains("linux") -> OperatingSystem.LINUX
            else -> OperatingSystem.UNKNOWN
        }
    }
}

enum class OperatingSystem {
    LINUX,
    MAC_OS,
    WINDOWS,
    UNKNOWN,
}
