package de.pflugradts.passbird.adapter.clipboard
import de.pflugradts.kotlinextensions.tryCatching
import de.pflugradts.passbird.application.ClipboardAdapterPort
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.failure.ClipboardFailure
import de.pflugradts.passbird.application.failure.reportFailure
import de.pflugradts.passbird.domain.model.transfer.Output
import java.security.MessageDigest
private const val MILLI_SECONDS = 1000L
class ClipboardService(
    private val clipboardGateway: ClipboardGateway,
    private val configuration: ReadableConfiguration,
    private val resetScheduler: ClipboardResetScheduler = ThreadClipboardResetScheduler(),
) : ClipboardAdapterPort {
    private val nativeToolingEnabled: Boolean get() = configuration.adapter.clipboard.nativeTooling.enabled
    private val isResetEnabled: Boolean get() = configuration.adapter.clipboard.reset.enabled
    private val delaySeconds: Int get() = configuration.adapter.clipboard.reset.delaySeconds
    private val cleanerLock = Any()
    private var cleanerGeneration = 0L
    private var copiedDigest: ByteArray = ByteArray(0)
    override fun post(output: Output) = tryCatching {
        synchronized(cleanerLock) {
            val text = output.shell.asString()
            clipboardGateway.copy(text, nativeToolingEnabled)
            copiedDigest = digestOf(text)
            cleanerGeneration += 1
            cleanerGeneration
        }
    }.onFailure {
        reportFailure(ClipboardFailure(it))
    }.onSuccess(::scheduleCleaner).map {}
    private fun scheduleCleaner(generation: Long) {
        if (isResetEnabled) {
            resetScheduler.schedule(delaySeconds * MILLI_SECONDS, { clearClipboard(generation) }) { error ->
                reportFailure(ClipboardFailure(error))
            }
        }
    }

    private fun clearClipboard(generation: Long) {
        synchronized(cleanerLock) {
            if (cleanerGeneration == generation && stillHoldsCopiedValue()) {
                tryCatching { clipboardGateway.copy("", nativeToolingEnabled) }.onFailure { reportFailure(ClipboardFailure(it)) }
            }
        }
    }

    private fun stillHoldsCopiedValue(): Boolean {
        val current = clipboardGateway.read(nativeToolingEnabled) ?: return true
        return MessageDigest.isEqual(digestOf(current), copiedDigest)
    }

    private fun digestOf(text: String) = MessageDigest.getInstance("SHA-256").digest(text.trimEnd('\r', '\n').toByteArray())
}

fun interface ClipboardResetScheduler {
    fun schedule(delayMillis: Long, task: () -> Unit, onFailure: (Exception) -> Unit)
}

class ThreadClipboardResetScheduler : ClipboardResetScheduler {
    override fun schedule(delayMillis: Long, task: () -> Unit, onFailure: (Exception) -> Unit) {
        Thread {
            try {
                Thread.sleep(delayMillis)
                task()
            } catch (error: InterruptedException) {
                onFailure(error)
            } catch (error: IllegalArgumentException) {
                onFailure(error)
            }
        }.start()
    }
}
