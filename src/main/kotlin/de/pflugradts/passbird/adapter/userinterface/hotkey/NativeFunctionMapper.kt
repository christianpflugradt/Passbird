package de.pflugradts.passbird.adapter.userinterface.hotkey

import com.sun.jna.FunctionMapper
import com.sun.jna.Library

internal fun nativeFunctionName(nativeNames: List<String>, kotlinName: String) =
    nativeNames.first { it.replace("_", "").equals(kotlinName, ignoreCase = true) }

internal fun nativeLibraryOptions(nativeNames: List<String>) = mapOf(
    Library.OPTION_FUNCTION_MAPPER to FunctionMapper { _, method -> nativeFunctionName(nativeNames, method.name) },
)
