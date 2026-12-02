package de.pflugradts.passbird.adapter.userinterface.hotkey

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import de.pflugradts.passbird.adapter.userinterface.hotkey.carbon.CarbonMacOsGlobalHotkeyRegistrar
import de.pflugradts.passbird.application.GlobalHotkeyAdapterPort
import de.pflugradts.passbird.application.GlobalHotkeyBackend
import de.pflugradts.passbird.application.GlobalHotkeyBackendPolicy
import de.pflugradts.passbird.application.GlobalHotkeyRegistrarBackend
import de.pflugradts.passbird.application.RegisteredGlobalHotkey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal class GlobalHotkeyService(
    private val backend: GlobalHotkeyBackend = GlobalHotkeyBackend.AUTO,
    private val runtimeEnvironment: RuntimeEnvironment = RuntimeEnvironment(),
    private val windowsRegistrarFactory: () -> PlatformHotkeyRegistrar = { WindowsGlobalHotkeyRegistrar() },
    private val carbonRegistrarFactory: () -> PlatformHotkeyRegistrar = { CarbonMacOsGlobalHotkeyRegistrar() },
    private val quartzRegistrarFactory: () -> PlatformHotkeyRegistrar = { QuartzMacOsGlobalHotkeyRegistrar() },
    private val x11RegistrarFactory: () -> PlatformHotkeyRegistrar = { X11GlobalHotkeyRegistrar() },
) : GlobalHotkeyAdapterPort {
    private val backendPolicy by lazy {
        backend.resolvePolicy(
            osName = runtimeEnvironment.osName,
            display = runtimeEnvironment.display,
        )
    }

    override fun prepareOnStartup() = if (backendPolicy.preparesOnStartup) {
        runCatching { registrarFactory(backendPolicy).prepareOnStartup() }.getOrDefault(true)
    } else {
        true
    }

    override fun register(key: Char): RegisteredGlobalHotkey? = runCatching {
        if (backendPolicy.isSupported) {
            registrarFactory(backendPolicy).register(key.uppercaseChar())
        } else {
            null
        }
    }.getOrNull()
    private fun registrarFactory(backendPolicy: GlobalHotkeyBackendPolicy) = when (backendPolicy.registrarBackend) {
        GlobalHotkeyRegistrarBackend.WIN32 -> windowsRegistrarFactory()
        GlobalHotkeyRegistrarBackend.CARBON -> carbonRegistrarFactory()
        GlobalHotkeyRegistrarBackend.QUARTZ -> quartzRegistrarFactory()
        GlobalHotkeyRegistrarBackend.X11 -> x11RegistrarFactory()
        null -> UnsupportedGlobalHotkeyRegistrar()
    }
}

data class RuntimeEnvironment(
    val osName: String = System.getProperty("os.name").orEmpty(),
    val display: String? = System.getenv("DISPLAY"),
)

internal interface PlatformHotkeyRegistrar {
    fun prepareOnStartup(): Boolean = true
    fun register(key: Char): RegisteredGlobalHotkey?
}

internal class UnsupportedGlobalHotkeyRegistrar : PlatformHotkeyRegistrar {
    override fun register(key: Char) = null
}

internal open class BackgroundHotkeyRegistration : RegisteredGlobalHotkey {
    private val nextActions = Semaphore(0)
    private val started = CountDownLatch(1)
    protected val running = AtomicBoolean(true)
    private val registered = AtomicBoolean(false)
    private var worker: Thread? = null

    protected fun start(name: String, run: () -> Unit) {
        worker = Thread({
            run()
        }, name).apply {
            isDaemon = true
            start()
        }
    }

    protected fun markRegistered(success: Boolean) {
        registered.set(success)
        started.countDown()
    }

    protected fun signalNextAction() {
        nextActions.release()
    }

    fun awaitRegistration() = started.await(STARTUP_TIMEOUT_SECONDS, TimeUnit.SECONDS) && registered.get()

    override fun awaitWithin(milliseconds: Long) = nextActions.tryAcquire(milliseconds, TimeUnit.MILLISECONDS)

    override fun release() {
        if (running.getAndSet(false)) {
            onRelease()
            worker?.join(JOIN_TIMEOUT_MILLISECONDS)
        }
    }

    protected open fun onRelease() {}

    companion object {
        private const val JOIN_TIMEOUT_MILLISECONDS = 500L
        private const val STARTUP_TIMEOUT_SECONDS = 5L
    }
}

internal class WindowsGlobalHotkeyRegistrar(
    private val user32Factory: () -> Win32User32 = Win32User32::instance,
    private val sleeper: (Long) -> Unit = Thread::sleep,
) : PlatformHotkeyRegistrar {
    override fun register(key: Char): RegisteredGlobalHotkey? =
        WindowsRegistration(key, user32Factory(), sleeper).takeIf(WindowsRegistration::awaitRegistration)

    internal class WindowsRegistration(
        private val key: Char,
        private val user32: Win32User32,
        private val sleeper: (Long) -> Unit,
    ) : BackgroundHotkeyRegistration() {
        init {
            start("passbird-hotkey-windows", ::runMessageLoop)
        }

        private fun runMessageLoop() {
            val msg = Win32Message()
            user32.peekMessage(message = msg, window = Pointer.NULL, minFilter = 0, maxFilter = 0, removeMessage = WIN32_PM_NOREMOVE)
            val hotkeyRegistered = user32.registerHotKey(
                window = Pointer.NULL,
                id = HOTKEY_ID,
                fsModifiers = WIN32_MOD_CONTROL or WIN32_MOD_SHIFT,
                virtualKey = key.code,
            )
            markRegistered(hotkeyRegistered)
            if (hotkeyRegistered) {
                try {
                    pollMessages(msg)
                } finally {
                    user32.unregisterHotKey(Pointer.NULL, HOTKEY_ID)
                }
            }
        }

        private fun pollMessages(msg: Win32Message) {
            while (running.get()) {
                while (user32.peekMessage(
                        message = msg,
                        window = Pointer.NULL,
                        minFilter = 0,
                        maxFilter = 0,
                        removeMessage = WIN32_PM_REMOVE,
                    )
                ) {
                    if (msg.message == WIN32_WM_HOTKEY) {
                        signalNextAction()
                    }
                }
                sleeper(POLL_INTERVAL_MILLISECONDS)
            }
        }
    }
}

internal class QuartzMacOsGlobalHotkeyRegistrar(
    private val keyCodeResolver: (Char) -> Int? = ::macOsKeyCode,
    private val runtimeFactory: () -> MacOsHotkeyRuntime = ::QuartzMacOsHotkeyRuntime,
) : PlatformHotkeyRegistrar {
    override fun prepareOnStartup(): Boolean {
        val runtime = runtimeFactory()
        val canListenGlobally = runtime.canListenGlobally()
        if (!canListenGlobally) {
            runtime.openPermissionSettings()
        }
        return canListenGlobally
    }

    override fun register(key: Char): RegisteredGlobalHotkey? = runCatching {
        keyCodeResolver(key)?.let { QuartzMacOsRegistration(it, runtimeFactory()).takeIf(QuartzMacOsRegistration::awaitRegistration) }
    }.getOrNull()

    internal class QuartzMacOsRegistration(
        private val keyCode: Int,
        private val runtime: MacOsHotkeyRuntime,
    ) : BackgroundHotkeyRegistration() {
        init {
            start("passbird-hotkey-macos-quartz", ::runHotkeyLoop)
        }

        private fun runHotkeyLoop() {
            val hotkeyLoop = runtime.open(keyCode, ::signalNextAction)
            markRegistered(hotkeyLoop != null)
            if (hotkeyLoop != null) {
                try {
                    while (running.get()) {
                        hotkeyLoop.poll(POLL_INTERVAL_MILLISECONDS)
                    }
                } finally {
                    hotkeyLoop.close()
                }
            }
        }
    }
}

internal class X11GlobalHotkeyRegistrar(
    private val x11Factory: () -> XLib = XLib::instance,
    private val sleeper: (Long) -> Unit = Thread::sleep,
) : PlatformHotkeyRegistrar {
    override fun register(key: Char): RegisteredGlobalHotkey? =
        X11Registration(key, x11Factory(), sleeper).takeIf(X11Registration::awaitRegistration)

    internal class X11Registration(
        key: Char,
        private val x11: XLib,
        private val sleeper: (Long) -> Unit,
    ) : BackgroundHotkeyRegistration() {
        private val keyName = key.uppercaseChar().toString()

        init {
            start("passbird-hotkey-x11", ::runEventLoop)
        }

        private fun runEventLoop() {
            val display = x11.xOpenDisplay(null)
            if (display == null) {
                markRegistered(false)
            } else {
                runEventLoop(display)
            }
        }

        private fun runEventLoop(display: Pointer) {
            val keySym = x11.xStringToKeysym(keyName)
            val keyCode = x11.xKeysymToKeycode(display, keySym)
            if (keySym == 0L || keyCode == 0) {
                x11.xCloseDisplay(display)
                markRegistered(false)
            } else {
                grabAndPoll(display, keyCode)
            }
        }

        private fun grabAndPoll(display: Pointer, keyCode: Int) {
            val rootWindow = x11.xDefaultRootWindow(display)
            val modifierMasks = modifierMasks(display)
            if (grabHotkey(display = display, keyCode = keyCode, rootWindow = rootWindow, modifierMasks = modifierMasks)) {
                markRegistered(true)
                try {
                    pollEvents(display)
                } finally {
                    releaseGrab(display = display, keyCode = keyCode, rootWindow = rootWindow, modifierMasks = modifierMasks)
                }
            } else {
                releaseGrab(display = display, keyCode = keyCode, rootWindow = rootWindow, modifierMasks = modifierMasks)
                markRegistered(false)
            }
        }

        private fun pollEvents(display: Pointer) {
            val event = XEvent()
            while (running.get()) {
                while (x11.xPending(display) > 0) {
                    x11.xNextEvent(display, event)
                    if (event.type == X11_KEY_PRESS) {
                        signalNextAction()
                    }
                }
                sleeper(POLL_INTERVAL_MILLISECONDS)
            }
        }

        private fun releaseGrab(display: Pointer, keyCode: Int, rootWindow: Long, modifierMasks: Set<Int>) {
            modifierMasks.forEach { modifierMask ->
                x11.xUngrabKey(display = display, keycode = keyCode, modifiers = modifierMask, grabWindow = rootWindow)
            }
            x11.xSync(display, false)
            x11.xCloseDisplay(display)
        }

        private fun modifierMasks(display: Pointer): Set<Int> {
            val baseModifierMask = X11_CONTROL_MASK or X11_SHIFT_MASK
            val capsLockMask = X11_LOCK_MASK
            val numLockMask = detectNumLockMask(display)
            return setOf(
                baseModifierMask,
                baseModifierMask or capsLockMask,
                baseModifierMask or numLockMask,
                baseModifierMask or capsLockMask or numLockMask,
            )
        }

        private fun detectNumLockMask(display: Pointer): Int {
            val numLockKeySym = x11.xStringToKeysym(X11_NUM_LOCK_KEY)
            val numLockKeyCode = x11.xKeysymToKeycode(display, numLockKeySym)
            val modifierKeymap = if (numLockKeySym == 0L || numLockKeyCode == 0) null else x11.xGetModifierMapping(display)
            return if (modifierKeymap == null) {
                0
            } else {
                try {
                    (0 until X11_MODIFIER_COUNT).firstOrNull { modifierIndex ->
                        (0 until modifierKeymap.maxKeysPerModifier).any { keyIndex ->
                            modifierKeymap.modifierMap?.let { map ->
                                map.getByte((modifierIndex * modifierKeymap.maxKeysPerModifier + keyIndex).toLong()).toInt() and BYTE_MASK
                            } == numLockKeyCode
                        }
                    }?.let { 1 shl it } ?: 0
                } finally {
                    freeModifierMapping(modifierKeymap)
                }
            }
        }

        private fun freeModifierMapping(modifierKeymap: XModifierKeymap) {
            x11.xFreeModifiermap(modifierKeymap)
        }

        private fun grabHotkey(display: Pointer, keyCode: Int, rootWindow: Long, modifierMasks: Set<Int>): Boolean {
            var badAccessDetected = false
            val errorHandler = XLib.XErrorHandler { _, errorEvent ->
                if (errorEvent != null && errorEvent.errorCode.toInt() == X11_BAD_ACCESS) {
                    badAccessDetected = true
                }
                0
            }
            val previousErrorHandler = x11.xSetErrorHandler(errorHandler)
            try {
                modifierMasks.forEach { modifierMask ->
                    x11.xGrabKey(
                        display = display,
                        keycode = keyCode,
                        modifiers = modifierMask,
                        grabWindow = rootWindow,
                        ownerEvents = true,
                        pointerMode = X11_GRAB_MODE_ASYNC,
                        keyboardMode = X11_GRAB_MODE_ASYNC,
                    )
                }
                x11.xSync(display, false)
            } finally {
                x11.xSetErrorHandler(previousErrorHandler)
            }
            return !badAccessDetected
        }
    }
}

internal interface Win32User32 : Library {
    fun registerHotKey(window: Pointer?, id: Int, fsModifiers: Int, virtualKey: Int): Boolean
    fun unregisterHotKey(window: Pointer?, id: Int): Boolean
    fun peekMessage(message: Win32Message, window: Pointer?, minFilter: Int, maxFilter: Int, removeMessage: Int): Boolean

    companion object {
        fun instance(): Win32User32 = Native.load(
            "user32",
            Win32User32::class.java,
            nativeLibraryOptions(listOf("RegisterHotKey", "UnregisterHotKey", "PeekMessage")),
        )
    }
}

internal interface MacOsHotkeyRuntime {
    fun canListenGlobally(): Boolean
    fun open(keyCode: Int, onNextAction: () -> Unit): MacOsHotkeyLoop?
    fun openPermissionSettings()
}

internal interface MacOsHotkeyLoop {
    fun poll(milliseconds: Long)
    fun close()
}

internal class QuartzMacOsHotkeyRuntime(
    private val quartz: Quartz = Quartz.instance(),
    private val coreFoundation: CoreFoundation = CoreFoundation.instance(),
    private val processStarter: (Array<String>) -> Process = { Runtime.getRuntime().exec(it) },
) : MacOsHotkeyRuntime {
    override fun canListenGlobally(): Boolean {
        val tap = quartz.cgEventTapCreate(
            tap = CG_SESSION_EVENT_TAP,
            place = CG_HEAD_INSERT_EVENT_TAP,
            options = CG_EVENT_TAP_LISTEN_ONLY,
            eventsOfInterest = 1L shl CG_EVENT_KEY_DOWN,
            callback = Quartz.noopCallback,
            userInfo = Pointer.NULL,
        ) ?: return false
        coreFoundation.cfRelease(tap)
        return true
    }

    override fun open(keyCode: Int, onNextAction: () -> Unit): MacOsHotkeyLoop? {
        val callback = Quartz.EventTapCallback { _, type, event, _ ->
            if (type == CG_EVENT_KEY_DOWN && event != null) {
                val actualKeyCode = quartz.cgEventGetIntegerValueField(event, CG_KEYBOARD_EVENT_KEYCODE_FIELD).toInt()
                val flags = quartz.cgEventGetFlags(event)
                if (actualKeyCode == keyCode && hasRequiredModifiers(flags)) {
                    onNextAction()
                }
            }
            event
        }
        val tap = quartz.cgEventTapCreate(
            tap = CG_SESSION_EVENT_TAP,
            place = CG_HEAD_INSERT_EVENT_TAP,
            options = CG_EVENT_TAP_LISTEN_ONLY,
            eventsOfInterest = 1L shl CG_EVENT_KEY_DOWN,
            callback = callback,
            userInfo = Pointer.NULL,
        )
        return tap?.let { openLoop(it, callback) }
    }

    private fun openLoop(tap: Pointer, callback: Quartz.EventTapCallback): MacOsHotkeyLoop? {
        val source = coreFoundation.cfMachPortCreateRunLoopSource(Pointer.NULL, tap, 0)
        val mode = source?.let {
            coreFoundation.cfStringCreateWithCString(Pointer.NULL, CF_RUN_LOOP_DEFAULT_MODE, CF_STRING_ENCODING_UTF8)
        }
        return when {
            source == null -> {
                coreFoundation.cfRelease(tap)
                null
            }

            mode == null -> {
                coreFoundation.cfRelease(source)
                coreFoundation.cfRelease(tap)
                null
            }

            else -> {
                activate(tap = tap, source = source, mode = mode, callback = callback)
            }
        }
    }

    private fun activate(tap: Pointer, source: Pointer, mode: Pointer, callback: Quartz.EventTapCallback): MacOsHotkeyLoop {
        val runLoop = coreFoundation.cfRunLoopGetCurrent()
        coreFoundation.cfRunLoopAddSource(runLoop, source, mode)
        quartz.cgEventTapEnable(tap, true)
        return QuartzMacOsHotkeyLoop(
            runLoop = runLoop,
            mode = mode,
            source = source,
            tap = tap,
            callback = callback,
            coreFoundation = coreFoundation,
        )
    }

    override fun openPermissionSettings() {
        runCatching {
            processStarter(arrayOf("open", "x-apple.systempreferences:com.apple.preference.security?Privacy_ListenEvent"))
        }
    }

    private fun hasRequiredModifiers(flags: Long) = flags and CG_EVENT_FLAG_MASK_CONTROL != 0L &&
        flags and CG_EVENT_FLAG_MASK_SHIFT != 0L
}

internal class QuartzMacOsHotkeyLoop(
    private val runLoop: Pointer,
    private val mode: Pointer,
    private val source: Pointer,
    private val tap: Pointer,
    val callback: Quartz.EventTapCallback,
    private val coreFoundation: CoreFoundation,
) : MacOsHotkeyLoop {
    override fun poll(milliseconds: Long) {
        coreFoundation.cfRunLoopRunInMode(mode, milliseconds.toDouble() / MILLISECONDS_PER_SECOND, true)
    }

    override fun close() {
        coreFoundation.cfRunLoopStop(runLoop)
        coreFoundation.cfRelease(source)
        coreFoundation.cfRelease(tap)
        coreFoundation.cfRelease(mode)
    }

    companion object {
        private const val MILLISECONDS_PER_SECOND = 1000.0
    }
}

internal interface Quartz : Library {
    fun cgEventTapCreate(
        tap: Int,
        place: Int,
        options: Int,
        eventsOfInterest: Long,
        callback: EventTapCallback,
        userInfo: Pointer?,
    ): Pointer?

    fun cgEventTapEnable(tap: Pointer, enable: Boolean)
    fun cgEventGetIntegerValueField(event: Pointer, field: Int): Long
    fun cgEventGetFlags(event: Pointer): Long

    fun interface EventTapCallback : Callback {
        fun callback(proxy: Pointer?, type: Int, event: Pointer?, userData: Pointer?): Pointer?
    }

    companion object {
        val noopCallback = EventTapCallback { _, _, event, _ -> event }

        fun instance(): Quartz = Native.load(
            "ApplicationServices",
            Quartz::class.java,
            nativeLibraryOptions(listOf("CGEventTapCreate", "CGEventTapEnable", "CGEventGetIntegerValueField", "CGEventGetFlags")),
        )
    }
}

internal interface CoreFoundation : Library {
    fun cfMachPortCreateRunLoopSource(allocator: Pointer?, port: Pointer, order: Int): Pointer?
    fun cfRunLoopGetCurrent(): Pointer
    fun cfRunLoopAddSource(runLoop: Pointer, source: Pointer, mode: Pointer)
    fun cfRunLoopRunInMode(mode: Pointer, seconds: Double, returnAfterSourceHandled: Boolean): Int
    fun cfRunLoopStop(runLoop: Pointer)
    fun cfStringCreateWithCString(allocator: Pointer?, value: String, encoding: Int): Pointer?
    fun cfRelease(reference: Pointer?)

    companion object {
        fun instance(): CoreFoundation = Native.load(
            "CoreFoundation",
            CoreFoundation::class.java,
            nativeLibraryOptions(
                listOf(
                    "CFMachPortCreateRunLoopSource",
                    "CFRunLoopGetCurrent",
                    "CFRunLoopAddSource",
                    "CFRunLoopRunInMode",
                    "CFRunLoopStop",
                    "CFStringCreateWithCString",
                    "CFRelease",
                ),
            ),
        )
    }
}

internal interface XLib : Library {
    fun xOpenDisplay(displayName: String?): Pointer?
    fun xDefaultRootWindow(display: Pointer): Long
    fun xStringToKeysym(string: String): Long
    fun xKeysymToKeycode(display: Pointer, keySym: Long): Int
    fun xGrabKey(
        display: Pointer,
        keycode: Int,
        modifiers: Int,
        grabWindow: Long,
        ownerEvents: Boolean,
        pointerMode: Int,
        keyboardMode: Int,
    )

    fun xUngrabKey(display: Pointer, keycode: Int, modifiers: Int, grabWindow: Long)
    fun xPending(display: Pointer): Int
    fun xNextEvent(display: Pointer, event: XEvent)
    fun xSetErrorHandler(handler: XErrorHandler?): XErrorHandler?
    fun xSync(display: Pointer, discard: Boolean): Int
    fun xCloseDisplay(display: Pointer): Int
    fun xGetModifierMapping(display: Pointer): XModifierKeymap?
    fun xFreeModifiermap(modifiermap: XModifierKeymap): Int

    fun interface XErrorHandler : Callback {
        fun callback(display: Pointer?, errorEvent: XErrorEvent?): Int
    }

    companion object {
        fun instance(): XLib = Native.load(
            "X11",
            XLib::class.java,
            nativeLibraryOptions(
                listOf(
                    "XOpenDisplay",
                    "XDefaultRootWindow",
                    "XStringToKeysym",
                    "XKeysymToKeycode",
                    "XGrabKey",
                    "XUngrabKey",
                    "XPending",
                    "XNextEvent",
                    "XSetErrorHandler",
                    "XSync",
                    "XCloseDisplay",
                    "XGetModifierMapping",
                    "XFreeModifiermap",
                ),
            ),
        )
    }
}

internal class Win32Point : Structure() {
    @JvmField
    var x = 0

    @JvmField
    var y = 0

    override fun getFieldOrder() = listOf("x", "y")
}

internal class Win32Message : Structure() {
    @JvmField
    var window: Pointer? = Pointer.NULL

    @JvmField
    var message = 0

    @JvmField
    var wParam: Pointer? = Pointer.NULL

    @JvmField
    var lParam: Pointer? = Pointer.NULL

    @JvmField
    var time = 0

    @JvmField
    var point = Win32Point()

    override fun getFieldOrder() = listOf("window", "message", "wParam", "lParam", "time", "point")
}

internal class XEvent : Structure() {
    @JvmField
    var type = 0

    @JvmField
    var padding = LongArray(24)

    override fun getFieldOrder() = listOf("type", "padding")
}

internal class XErrorEvent : Structure() {
    @JvmField
    var type = 0

    @JvmField
    var display: Pointer? = null

    @JvmField
    var resourceId = 0L

    @JvmField
    var serial = 0L

    @JvmField
    var errorCode: Byte = 0

    @JvmField
    var requestCode: Byte = 0

    @JvmField
    var minorCode: Byte = 0

    override fun getFieldOrder() = listOf("type", "display", "resourceId", "serial", "errorCode", "requestCode", "minorCode")
}

internal class XModifierKeymap : Structure() {
    @JvmField
    var maxKeysPerModifier = 0

    @JvmField
    var modifierMap: Pointer? = null

    override fun getFieldOrder() = listOf("maxKeysPerModifier", "modifierMap")
}

internal fun macOsKeyCode(key: Char) = MACOS_KEY_CODES[key]

private val MACOS_KEY_CODES = mapOf(
    'A' to 0x00,
    'B' to 0x0B,
    'C' to 0x08,
    'D' to 0x02,
    'E' to 0x0E,
    'F' to 0x03,
    'G' to 0x05,
    'H' to 0x04,
    'I' to 0x22,
    'J' to 0x26,
    'K' to 0x28,
    'L' to 0x25,
    'M' to 0x2E,
    'N' to 0x2D,
    'O' to 0x1F,
    'P' to 0x23,
    'Q' to 0x0C,
    'R' to 0x0F,
    'S' to 0x01,
    'T' to 0x11,
    'U' to 0x20,
    'V' to 0x09,
    'W' to 0x0D,
    'X' to 0x07,
    'Y' to 0x10,
    'Z' to 0x06,
)

private const val BYTE_MASK = 0xFF
private const val CF_RUN_LOOP_DEFAULT_MODE = "kCFRunLoopDefaultMode"
private const val CF_STRING_ENCODING_UTF8 = 0x08000100.toInt()
private const val CG_EVENT_FLAG_MASK_CONTROL = 1L shl 18
private const val CG_EVENT_FLAG_MASK_SHIFT = 1L shl 17
private const val CG_EVENT_KEY_DOWN = 10
private const val CG_EVENT_TAP_LISTEN_ONLY = 1
private const val CG_HEAD_INSERT_EVENT_TAP = 0
private const val CG_KEYBOARD_EVENT_KEYCODE_FIELD = 9
private const val CG_SESSION_EVENT_TAP = 1
private const val HOTKEY_ID = 1
private const val POLL_INTERVAL_MILLISECONDS = 50L
private const val WIN32_MOD_CONTROL = 0x0002
private const val WIN32_MOD_SHIFT = 0x0004
private const val WIN32_PM_NOREMOVE = 0x0000
private const val WIN32_PM_REMOVE = 0x0001
private const val WIN32_WM_HOTKEY = 0x0312
private const val X11_BAD_ACCESS = 10
private const val X11_CONTROL_MASK = 1 shl 2
private const val X11_GRAB_MODE_ASYNC = 1
private const val X11_KEY_PRESS = 2
private const val X11_LOCK_MASK = 1 shl 1
private const val X11_MODIFIER_COUNT = 8
private const val X11_NUM_LOCK_KEY = "Num_Lock"
private const val X11_SHIFT_MASK = 1 shl 0
