package de.pflugradts.kotlinextensions

import de.pflugradts.kotlinextensions.TryResult.Companion.failure
import de.pflugradts.kotlinextensions.TryResult.Companion.success

inline fun <R> tryCatching(block: () -> R) = runCatching(block).fold(
    onSuccess = { success(it) },
    onFailure = { ex -> if (ex is Exception) failure(ex) else throw ex },
)

@JvmInline
value class TryResult<R> private constructor(
    private val result: Result<R>,
) {
    val failure: Boolean get() = result.isFailure
    val success: Boolean get() = result.isSuccess

    fun exceptionOrNull() = result.exceptionOrNull() as? Exception

    fun getOrNull() = result.getOrNull()

    fun getOrThrow() = result.getOrThrow()

    infix fun getOrElse(other: R) = getOrNull() ?: other

    fun onFailure(action: (ex: Exception) -> Unit): TryResult<R> {
        exceptionOrNull()?.let(action)
        return this
    }

    fun onSuccess(action: (value: R) -> Unit): TryResult<R> {
        getOrNull()?.let(action)
        return this
    }

    fun <T> map(fn: (R) -> T): TryResult<T> = result.fold(
        onSuccess = { success(fn(it)) },
        onFailure = { TryResult(Result.failure(it)) },
    )

    fun retry(block: (TryResult<R>) -> TryResult<R>) = if (failure) block(this) else this

    companion object {
        fun <R> success(value: R) = TryResult(Result.success(value))
        fun <R> failure(ex: Exception) = TryResult<R>(Result.failure(ex))
    }
}
