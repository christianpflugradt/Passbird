package de.pflugradts.passbird.application

import de.pflugradts.kotlinextensions.CapturedOutputPrintStream
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT
import de.pflugradts.passbird.domain.model.slot.Slot.S1
import de.pflugradts.passbird.domain.model.slot.Slot.S2
import de.pflugradts.passbird.domain.model.slot.Slot.S3
import de.pflugradts.passbird.domain.model.slot.Slot.S4
import de.pflugradts.passbird.domain.model.slot.Slot.S5
import de.pflugradts.passbird.domain.model.slot.Slot.S6
import de.pflugradts.passbird.domain.model.slot.Slot.S7
import de.pflugradts.passbird.domain.model.slot.Slot.S8
import de.pflugradts.passbird.domain.model.slot.Slot.S9
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import strikt.api.expectThat
import strikt.assertions.containsExactly
import strikt.assertions.isEqualTo
import java.util.stream.Stream

class MainTest {

    val systemOperation = mockk<SystemOperation>()
    private val runContextSlot = slot<RunContext>()

    @BeforeEach
    fun setup() {
        mockMain(runContextSlot = runContextSlot, systemOperationMock = systemOperation, withMockedFileCheck = false)
    }

    @AfterEach
    fun cleanup() {
        unmockMain()
    }

    @Test
    fun `should delegate main directly to main run`() {
        val args = arrayOf("/foo")
        val mainRunArgs = slot<Array<String>>()
        every { main(any()) } answers { callOriginal() }
        every { mainRun(capture(mainRunArgs)) } returns Unit

        main(args)

        verify(exactly = 1) { mainRun(any()) }
        verify(exactly = 0) { mainBootLauncher(any<RunContext>()) }
        expectThat(mainRunArgs.captured.toList()).containsExactly("/foo")
    }

    // @verifies REQ-0001
    @Test
    fun `should set home to args and boot launcher`() {
        // given
        val givenHome = "/foo"
        every { systemOperation.exists(givenHome.toDirectory()) } returns true
        every { systemOperation.isDirectory(givenHome.toDirectory()) } returns true

        // when
        mainRun(arrayOf(givenHome))

        // then
        verify(exactly = 1) { mainBootLauncher(any<RunContext>()) }
        expectThat(capturedRunContext().homeDirectory) isEqualTo givenHome.toDirectory()
        expectThat(capturedRunContext().initialSlot) isEqualTo DEFAULT
    }

    // @verifies REQ-0001
    @Test
    fun `should exit if no home directory is passed`() {
        // given
        val captureSystemErr = CapturedOutputPrintStream.captureSystemErr()

        // when
        captureSystemErr.during {
            mainRun(emptyArray())
        }

        // then
        expectThat(captureSystemErr.capture) isEqualTo "Shutting down: No home directory was given upon starting Passbird.\n"
        verify(exactly = 1) { systemOperation.exit() }
    }

    // @verifies REQ-0001
    @Test
    fun `should exit if specified home directory does not exist`() {
        // given
        val givenHome = "/foo"
        every { systemOperation.exists(givenHome.toDirectory()) } returns false
        val captureSystemErr = CapturedOutputPrintStream.captureSystemErr()

        // when
        captureSystemErr.during {
            mainRun(arrayOf(givenHome))
        }

        // then
        expectThat(captureSystemErr.capture) isEqualTo "Shutting down: Specified home directory does not exist: $givenHome\n"
        verify(exactly = 1) { systemOperation.exit() }
    }

    @Test
    fun `should exit if specified home directory is not a directory`() {
        // given
        val givenHome = "/foo"
        every { systemOperation.exists(givenHome.toDirectory()) } returns true
        every { systemOperation.isDirectory(givenHome.toDirectory()) } returns false
        val captureSystemErr = CapturedOutputPrintStream.captureSystemErr()

        // when
        captureSystemErr.during {
            mainRun(arrayOf(givenHome))
        }

        // then
        expectThat(captureSystemErr.capture) isEqualTo "Shutting down: Specified home directory is actually not a directory: $givenHome\n"
        verify(exactly = 1) { systemOperation.exit() }
    }

    // @verifies REQ-0038
    @ParameterizedTest
    @MethodSource("expectedValidNestSlotMapping")
    fun `should persist initial nest`(givenParam: String, expectedInitialSlot: Slot) {
        // given
        val givenHome = "/foo"
        every { systemOperation.exists(givenHome.toDirectory()) } returns true
        every { systemOperation.isDirectory(givenHome.toDirectory()) } returns true

        // when
        mainRun(arrayOf(givenHome, givenParam))

        // then
        verify(exactly = 1) { mainBootLauncher(any<RunContext>()) }
        expectThat(capturedRunContext().initialSlot) isEqualTo expectedInitialSlot
    }

    // @verifies REQ-0001
    @ParameterizedTest
    @MethodSource("expectedInvalidNestSlotParameters")
    fun `should exit if specified initial nest is not supported`(givenParam: String) {
        // given
        val givenHome = "/foo"
        every { systemOperation.exists(givenHome.toDirectory()) } returns true
        every { systemOperation.isDirectory(givenHome.toDirectory()) } returns true
        val captureSystemErr = CapturedOutputPrintStream.captureSystemErr()

        // when
        captureSystemErr.during {
            mainRun(arrayOf(givenHome, givenParam))
        }

        // then
        expectThat(captureSystemErr.capture) isEqualTo
            "Shutting down: Specified initial Nest Slot is not supported: $givenParam\n"
        verify(exactly = 0) { mainBootLauncher(any<RunContext>()) }
        verify(exactly = 1) { systemOperation.exit() }
    }

    @ParameterizedTest
    @MethodSource("expectedLauncherHotkeyResolution")
    fun `should run launcher with resolved global hotkey settings`(
        globalHotkeyEnabled: Boolean,
        globalHotkeyBackend: GlobalHotkeyBackend,
    ) {
        val recordedSettings = mutableListOf<Pair<Boolean, GlobalHotkeyBackend>>()
        var bootCount = 0

        mainBootLauncher(
            MainLauncherRuntime(
                globalHotkeyEnabled = globalHotkeyEnabled,
                globalHotkeyBackend = globalHotkeyBackend,
                boot = { bootCount++ },
            ),
        ) { enabled, backend, boot ->
            recordedSettings += enabled to backend
            boot()
        }

        expectThat(recordedSettings).containsExactly(globalHotkeyEnabled to globalHotkeyBackend)
        expectThat(bootCount).isEqualTo(1)
    }

    private fun capturedRunContext() = runContextSlot.captured

    companion object {
        @JvmStatic
        fun expectedValidNestSlotMapping(): Stream<Arguments> = Stream.of(
            Arguments.of("1", S1),
            Arguments.of("2", S2),
            Arguments.of("3", S3),
            Arguments.of("4", S4),
            Arguments.of("5", S5),
            Arguments.of("6", S6),
            Arguments.of("7", S7),
            Arguments.of("8", S8),
            Arguments.of("9", S9),
        )

        @JvmStatic
        fun expectedInvalidNestSlotParameters(): Stream<Arguments> = Stream.of(
            Arguments.of(""),
            Arguments.of("0"),
            Arguments.of("-1"),
            Arguments.of("10"),
            Arguments.of("foo"),
            Arguments.of("n1"),
        )

        @JvmStatic
        fun expectedLauncherHotkeyResolution(): Stream<Arguments> = Stream.of(
            Arguments.of(false, GlobalHotkeyBackend.AUTO),
            Arguments.of(true, GlobalHotkeyBackend.QUARTZ),
            Arguments.of(true, GlobalHotkeyBackend.CARBON),
            Arguments.of(true, GlobalHotkeyBackend.AUTO),
        )
    }
}
