package de.pflugradts.passbird.application

import de.pflugradts.kotlinextensions.TryResult.Companion.failure
import de.pflugradts.kotlinextensions.TryResult.Companion.success
import de.pflugradts.passbird.application.exchange.ExchangeFactory
import de.pflugradts.passbird.domain.model.egg.Egg
import de.pflugradts.passbird.domain.model.nest.Nest.Companion.createNest
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.shell.fakeDec
import io.mockk.every
import io.mockk.mockk

fun fakeExchangeAdapterPort(
    forExchangeFactory: ExchangeFactory,
    withEggs: List<Egg> = emptyList(),
    withReceiveFailure: Exception? = null,
    withSendFailure: Exception? = null,
): ExchangeAdapterPort {
    val instance = mockk<ExchangeAdapterPort>()
    every { instance.send(any(), any()) } answers {
        withSendFailure?.let { value -> failure(value) } ?: success(Unit)
    }
    every { instance.receive(any()) } answers {
        if (withReceiveFailure != null) failure(withReceiveFailure) else success(withEggs.toPasswordInfosByNest())
    }
    every { forExchangeFactory.createPasswordExchange() } returns instance
    return instance
}

private fun List<Egg>.toPasswordInfosByNest() = groupBy { element -> element.associatedNest() }
    .mapKeys { (nest, _) -> createNest(shellOf(nest.name), nest) }
    .mapValues { (_, eggs) ->
        eggs.map { element ->
            PasswordInfo(
                first = ShellPair(element.viewEggId().fakeDec(), element.viewPassword().fakeDec()),
                second = emptyList(),
            )
        }.toMutableList()
    }
