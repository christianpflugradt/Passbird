package de.pflugradts.passbird.domain.model.shell

import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.sign

private val sortReference = buildSortReference()

private fun buildSortReference(): Map<Int, Int> {
    val sortReferenceMap = mutableMapOf<Int, Int>()
    val index = AtomicInteger(0)
    val assignSlot: (Int) -> Unit = { sortReferenceMap[it] = index.getAndIncrement() }
    for (value in MIN_ASCII_VALUE..MAX_ASCII_VALUE) {
        if (PlainValue.plainValueOf(value).isSymbol) assignSlot(value)
    }
    for (value in FIRST_DIGIT_INDEX..LAST_DIGIT_INDEX) {
        assignSlot(value)
    }
    val lowercaseRange = FIRST_LOWERCASE_INDEX..LAST_LOWERCASE_INDEX
    val uppercaseRange = FIRST_UPPERCASE_INDEX..LAST_UPPERCASE_INDEX
    lowercaseRange.forEachIndexed { i, _ ->
        sortReferenceMap[uppercaseRange.elementAt(i)] = index.get()
        sortReferenceMap[lowercaseRange.elementAt(i)] = index.getAndIncrement()
    }
    return sortReferenceMap.toMap()
}

class ShellComparator : Comparator<Shell> {
    override fun compare(shell1: Shell, shell2: Shell): Int {
        if (shell1 == shell2) return 0
        val reverse = shell1.size > shell2.size
        val b1 = if (reverse) shell2.toByteArray() else shell1.toByteArray()
        val b2 = if (reverse) shell1.toByteArray() else shell2.toByteArray()
        val result = firstDifference(b1, b2) ?: if (b1.size == b2.size) 0 else -1
        return if (reverse) result * -1 else result
    }

    private fun firstDifference(b1: ByteArray, b2: ByteArray): Int? = b1.indices.firstNotNullOfOrNull { index ->
        sortReference.getValue(b1[index].toInt()).compareTo(sortReference.getValue(b2[index].toInt())).sign.takeIf { it != 0 }
    }
}
