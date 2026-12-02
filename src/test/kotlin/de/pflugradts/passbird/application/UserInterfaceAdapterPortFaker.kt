package de.pflugradts.passbird.application

import de.pflugradts.passbird.domain.model.transfer.Input
import de.pflugradts.passbird.domain.model.transfer.Output
import io.mockk.every
import java.util.concurrent.atomic.AtomicInteger

fun fakeUserInterfaceAdapterPort(
    instance: UserInterfaceAdapterPort,
    withReceiveConfirmation: Boolean = false,
    withReceiveYes: Boolean = false,
    withTheseYesInputs: List<Boolean> = emptyList(),
    withTheseInputs: List<Input> = emptyList(),
    withTheseSecureInputs: List<Input> = emptyList(),
) {
    val inputCount = AtomicInteger(0)
    every { instance.receive() } answers { withTheseInputs[inputCount.getAndIncrement()] }
    every { instance.receive(*anyVararg<Output>()) } answers { withTheseInputs[inputCount.getAndIncrement()] }
    val secureInputCount = AtomicInteger(0)
    every { instance.receiveSecurely() } answers { withTheseSecureInputs[secureInputCount.getAndIncrement()] }
    every { instance.receiveSecurely(any<Output>()) } answers { withTheseSecureInputs[secureInputCount.getAndIncrement()] }
    every { instance.receiveConfirmation(any<Output>()) } returns withReceiveConfirmation
    if (withTheseYesInputs.isEmpty()) {
        every { instance.receiveYes(any<Output>()) } returns withReceiveYes
    } else {
        val yesInputCount = AtomicInteger(0)
        every { instance.receiveYes(any<Output>()) } answers { withTheseYesInputs[yesInputCount.getAndIncrement()] }
    }
    every { instance.send(any<Output>()) } returns Unit
    every { instance.send(any<List<Output>>()) } returns Unit
    every { instance.sendLineBreak() } returns Unit
    every { instance.warningSound() } returns Unit
}
