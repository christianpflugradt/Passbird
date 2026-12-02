package de.pflugradts.passbird.application.passwordtree

import de.pflugradts.passbird.domain.model.shell.EncryptedShell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf

fun checksum(bytes: ByteArray) = bytes.fold(0) { acc, byte -> Integer.sum(acc, byte.toInt()) }.toByte()
fun signature() = SIGNATURE.copyOf()
fun signatureSize() = signature().size
fun intBytes() = Integer.BYTES
fun placeHolder() = EncryptedShell(payload = shellOf("placeholder"), iv = shellOf("000000000000"))
fun currentPasswordTreePayloadFormatMarker() = Int.MAX_VALUE

const val CHECKSUM_BYTES = 1
const val CURRENT_PASSWORD_TREE_PAYLOAD_VERSION = 1
const val YOLK_INT_FIELDS = 4
private val SIGNATURE = byteArrayOf(0x0, 0x50, 0x77, 0x4D, 0x61, 0x6E, 0x36, 0x0)
