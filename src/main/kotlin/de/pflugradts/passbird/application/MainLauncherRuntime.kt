package de.pflugradts.passbird.application

data class MainLauncherRuntime(
    val globalHotkeyEnabled: Boolean,
    val globalHotkeyBackend: GlobalHotkeyBackend,
    val boot: () -> Unit,
)
