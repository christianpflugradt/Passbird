package de.pflugradts.passbird.domain.service.password.tree

import de.pflugradts.kotlinextensions.TryResult.Companion.failure
import de.pflugradts.kotlinextensions.TryResult.Companion.success
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.egg.FavoriteMap
import de.pflugradts.passbird.domain.model.egg.MemoryMap
import de.pflugradts.passbird.domain.model.shell.Shell
import io.mockk.every
import io.mockk.mockk

fun fakePasswordTreeAdapterPort(
    withEggs: List<Egg> = emptyList(),
    withFavorites: FavoriteMap = emptyFavorites(),
    withMemory: MemoryMap = emptyMemory(),
    withNests: List<Shell> = emptyList(),
    withSyncFailure: Exception? = null,
): PasswordTreeAdapterPort {
    val instance = mockk<PasswordTreeAdapterPort>()
    every { instance.restore() } returns EggStreamSupplier(
        delegate = { withEggs.stream() },
        memory = withMemory,
        favorites = withFavorites,
        nests = withNests,
    )
    every { instance.sync(any()) } answers {
        withSyncFailure?.let { value -> failure(value) } ?: success(Unit)
    }
    return instance
}
