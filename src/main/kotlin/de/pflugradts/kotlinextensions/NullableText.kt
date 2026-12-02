package de.pflugradts.kotlinextensions

private const val NULL_TEXT = "null"

fun Any?.orNullText(): String = this?.toString() ?: NULL_TEXT
