
package de.pflugradts.passbird.adapter.userinterface.hotkey.carbon

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.PointerByReference
import de.pflugradts.passbird.adapter.userinterface.hotkey.PlatformHotkeyRegistrar
import de.pflugradts.passbird.adapter.userinterface.hotkey.macOsKeyCode
import de.pflugradts.passbird.adapter.userinterface.hotkey.nativeLibraryOptions
import de.pflugradts.passbird.application.RegisteredGlobalHotkey
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal interface CarbonHotkeyRuntime {
    fun open(keyCode: Int, onNextAction: () -> Unit): CarbonMacOsHotkeySession?
}

internal interface CarbonMacOsHotkeySession {
    fun close()
}

internal class CarbonMacOsGlobalHotkeyRegistrar(
    private val keyCodeResolver: (Char) -> Int? = ::macOsKeyCode,
    private val runtimeFactory: () -> CarbonHotkeyRuntime = ::CarbonMacOsHotkeyRuntime,
) : PlatformHotkeyRegistrar {
    override fun register(key: Char): RegisteredGlobalHotkey? = runCatching {
        keyCodeResolver(key)
            ?.let { CarbonMacOsRegistration.open(it, runtimeFactory()) }
    }.getOrNull()
    internal class CarbonMacOsRegistration(
        private val session: CarbonMacOsHotkeySession,
        private val nextActions: Semaphore,
    ) : RegisteredGlobalHotkey {
        private val released = AtomicBoolean(false)

        override fun awaitWithin(milliseconds: Long) = nextActions.tryAcquire(milliseconds, TimeUnit.MILLISECONDS)

        override fun release() {
            if (released.compareAndSet(false, true)) {
                session.close()
            }
        }

        companion object {
            fun open(keyCode: Int, runtime: CarbonHotkeyRuntime): CarbonMacOsRegistration? {
                val nextActions = Semaphore(0)
                val session = runtime.open(keyCode) {
                    nextActions.release()
                } ?: return null
                return CarbonMacOsRegistration(session, nextActions)
            }
        }
    }
}

internal class CarbonMacOsHotkeyRuntime(
    private val carbon: Carbon = Carbon.instance(),
    private val applicationRuntime: CarbonMacOsApplicationRuntime = ObjectiveCCarbonMacOsApplicationRuntime(),
    private val mainThreadExecutor: CarbonMacOsMainThreadExecutor = CarbonMacOsRuntimeContextExecutor,
) : CarbonHotkeyRuntime {
    override fun open(keyCode: Int, onNextAction: () -> Unit): CarbonMacOsHotkeySession? = mainThreadExecutor.dispatch {
        applicationRuntime.sharedApplication()
            ?.let { carbon.getApplicationEventTarget() }
            ?.let { eventTarget -> installHotkey(eventTarget, keyCode, onNextAction) }
    }

    private fun installHotkey(eventTarget: Pointer, keyCode: Int, onNextAction: () -> Unit): CarbonMacOsHotkeySession? {
        val eventType = CarbonEventTypeSpec().apply {
            eventClass = CARBON_EVENT_CLASS_KEYBOARD
            eventKind = CARBON_EVENT_HOTKEY_PRESSED
            write()
        }
        val eventHandler = Carbon.EventHandler { _, _, _ ->
            onNextAction()
            CARBON_SUCCESS
        }
        val eventHandlerReference = PointerByReference()
        val handlerInstalled = carbon.installEventHandler(
            target = eventTarget,
            handler = eventHandler,
            numTypes = 1,
            eventTypes = eventType,
            userData = Pointer.NULL,
            eventHandlerRef = eventHandlerReference,
        ) == CARBON_SUCCESS
        return if (handlerInstalled) {
            registerHotkey(
                eventTarget = eventTarget,
                keyCode = keyCode,
                eventHandler = eventHandler,
                eventHandlerReference = eventHandlerReference,
            )
        } else {
            null
        }
    }

    private fun registerHotkey(
        eventTarget: Pointer,
        keyCode: Int,
        eventHandler: Carbon.EventHandler,
        eventHandlerReference: PointerByReference,
    ): CarbonMacOsHotkeySession? {
        val hotkeyReference = PointerByReference()
        val hotkeyId = CarbonEventHotkeyId.ByValue().apply {
            signature = CARBON_HOTKEY_SIGNATURE
            id = CARBON_HOTKEY_ID
            write()
        }
        val hotkeyRegistered = carbon.registerEventHotKey(
            keyCode = keyCode,
            modifiers = CARBON_CONTROL_KEY or CARBON_SHIFT_KEY,
            hotkeyId = hotkeyId,
            target = eventTarget,
            options = 0,
            hotkeyRef = hotkeyReference,
        ) == CARBON_SUCCESS
        return if (hotkeyRegistered) {
            CarbonMacOsHotkeyLoop(
                carbon = carbon,
                hotkeyReference = hotkeyReference.value,
                eventHandlerReference = eventHandlerReference.value,
                eventHandler = eventHandler,
                mainThreadExecutor = mainThreadExecutor,
            )
        } else {
            eventHandlerReference.value?.let(carbon::removeEventHandler)
            null
        }
    }
}

internal object CarbonMacOsRuntimeContextExecutor : CarbonMacOsMainThreadExecutor {
    override fun <T> dispatch(work: () -> T): T = CarbonMacOsRuntimeContext.dispatch(work)
        ?: error("Carbon macOS main thread runtime is not active")
}

internal class CarbonMacOsHotkeyLoop(
    private val carbon: Carbon,
    private val hotkeyReference: Pointer?,
    private val eventHandlerReference: Pointer?,
    val eventHandler: Carbon.EventHandler,
    private val mainThreadExecutor: CarbonMacOsMainThreadExecutor,
) : CarbonMacOsHotkeySession {
    private val closed = AtomicBoolean(false)

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            runCatching {
                mainThreadExecutor.dispatch {
                    hotkeyReference?.let(carbon::unregisterEventHotKey)
                    eventHandlerReference?.let(carbon::removeEventHandler)
                }
            }
        }
    }
}

internal interface Carbon : Library {
    fun getApplicationEventTarget(): Pointer?
    fun installEventHandler(
        target: Pointer,
        handler: EventHandler,
        numTypes: Int,
        eventTypes: CarbonEventTypeSpec,
        userData: Pointer?,
        eventHandlerRef: PointerByReference,
    ): Int

    fun registerEventHotKey(
        keyCode: Int,
        modifiers: Int,
        hotkeyId: CarbonEventHotkeyId.ByValue,
        target: Pointer,
        options: Int,
        hotkeyRef: PointerByReference,
    ): Int

    fun unregisterEventHotKey(hotkeyRef: Pointer): Int
    fun removeEventHandler(eventHandlerRef: Pointer): Int

    fun interface EventHandler : Callback {
        fun callback(nextHandler: Pointer?, event: Pointer?, userData: Pointer?): Int
    }

    companion object {
        fun instance(): Carbon = Native.load(
            "/System/Library/Frameworks/Carbon.framework/Frameworks/HIToolbox.framework/HIToolbox",
            Carbon::class.java,
            nativeLibraryOptions(
                listOf(
                    "GetApplicationEventTarget",
                    "InstallEventHandler",
                    "RegisterEventHotKey",
                    "UnregisterEventHotKey",
                    "RemoveEventHandler",
                ),
            ),
        )
    }
}

@Structure.FieldOrder("eventClass", "eventKind")
internal class CarbonEventTypeSpec : Structure() {
    @JvmField
    var eventClass = 0

    @JvmField
    var eventKind = 0
}

@Structure.FieldOrder("signature", "id")
internal open class CarbonEventHotkeyId : Structure() {
    @JvmField
    var signature = 0

    @JvmField
    var id = 0

    class ByValue : CarbonEventHotkeyId(), Structure.ByValue
}

private fun fourCC(value: String) = value.fold(0) { code, char -> code shl Byte.SIZE_BITS or char.code }

private const val CARBON_CONTROL_KEY = 1 shl 12
private const val CARBON_SHIFT_KEY = 1 shl 9
private const val CARBON_EVENT_HOTKEY_PRESSED = 6
private const val CARBON_SUCCESS = 0
private const val CARBON_HOTKEY_ID = 1
private val CARBON_EVENT_CLASS_KEYBOARD = fourCC("keyb")
private val CARBON_HOTKEY_SIGNATURE = fourCC("PSBD")
