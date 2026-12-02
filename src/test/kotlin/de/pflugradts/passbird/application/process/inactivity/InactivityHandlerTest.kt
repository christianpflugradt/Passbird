package de.pflugradts.passbird.application.process.inactivity

import de.pflugradts.passbird.application.commandhandling.CommandBus
import de.pflugradts.passbird.application.commandhandling.command.QuitCommand
import de.pflugradts.passbird.application.commandhandling.command.QuitReason.INACTIVITY
import de.pflugradts.passbird.application.configuration.Configuration
import de.pflugradts.passbird.application.configuration.fakeConfiguration
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.application.util.fakeSystemOperation
import io.mockk.Called
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isTrue
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

private const val FIVE_MINUTES = 5 * 60

class InactivityHandlerTest {

    private val commandBus = mockk<CommandBus>(relaxed = true)
    private val configuration = mockk<Configuration>()
    private val inactivityTerminationSignal = InactivityTerminationSignal()
    private val systemOperation = mockk<SystemOperation>()
    private val clock = AdjustableClock()

    @BeforeEach
    fun setup() {
        clock.setEpochSecond(0)
        fakeSystemOperation(instance = systemOperation, withClock = clock)
        fakeConfiguration(instance = configuration, withInactivityTimeLimit = FIVE_MINUTES / 60)
    }

    // @verifies REQ-0024
    @Test
    fun `should request termination when inactivity limit is exceeded`() {
        // given
        val inactivityHandler =
            InactivityHandler(
                commandBus = commandBus,
                configuration = configuration,
                inactivityTerminationSignal = inactivityTerminationSignal,
                systemOperation = systemOperation,
            )
        inactivityHandler.registerInteraction()

        // when
        clock.setEpochSecond((FIVE_MINUTES + 1).toLong())
        inactivityHandler.checkInactivity()

        // then
        verify { commandBus wasNot Called }
        expectThat(inactivityTerminationSignal.isRequested()).isTrue()
    }

    // @verifies REQ-0024
    @Test
    fun `should not request termination when inactivity limit is not exceeded`() {
        // given
        val inactivityHandler =
            InactivityHandler(
                commandBus = commandBus,
                configuration = configuration,
                inactivityTerminationSignal = inactivityTerminationSignal,
                systemOperation = systemOperation,
            )
        inactivityHandler.registerInteraction()

        // when
        clock.setEpochSecond((FIVE_MINUTES - 1).toLong())
        inactivityHandler.checkInactivity()

        // then
        verify { commandBus wasNot Called }
        expectThat(inactivityTerminationSignal.isRequested()).isFalse()
    }

    // @verifies REQ-0024
    @Test
    fun `should send quit command when pending termination is handled`() {
        // given
        val inactivityHandler =
            InactivityHandler(
                commandBus = commandBus,
                configuration = configuration,
                inactivityTerminationSignal = inactivityTerminationSignal,
                systemOperation = systemOperation,
            )
        val commandSlot = slot<QuitCommand>()
        inactivityTerminationSignal.request()

        // when
        inactivityHandler.handlePendingTermination()

        // then
        verify { commandBus.post(capture(commandSlot)) }
        expectThat(commandSlot.isCaptured).isTrue()
        expectThat(commandSlot.captured.quitReason) isEqualTo INACTIVITY
        expectThat(inactivityTerminationSignal.isRequested()).isFalse()
    }

    @Test
    fun `should handle pending termination only once`() {
        // given
        val inactivityHandler =
            InactivityHandler(
                commandBus = commandBus,
                configuration = configuration,
                inactivityTerminationSignal = inactivityTerminationSignal,
                systemOperation = systemOperation,
            )
        inactivityTerminationSignal.request()

        // when
        inactivityHandler.handlePendingTermination()
        inactivityHandler.handlePendingTermination()

        // then
        verify(exactly = 1) { commandBus.post(any()) }
    }

    private class AdjustableClock(
        private var currentInstant: Instant = Instant.EPOCH,
    ) : Clock() {
        fun setEpochSecond(epochSecond: Long) {
            currentInstant = Instant.ofEpochSecond(epochSecond)
        }

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = currentInstant
    }
}
