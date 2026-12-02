package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.passbird.domain.model.egg.Egg.Companion.createEgg
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.shell.fakeEnc
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slot.DEFAULT

fun createEggForTesting(
    withEggIdShell: Shell = shellOf("EggId"),
    withPasswordShell: Shell = shellOf("Password"),
    withSlot: Slot = DEFAULT,
    withProteins: Map<Slot, ShellPair> = emptyMap(),
    withYolk: TestYolkData? = null,
    withTrashed: Boolean = false,
    withDeletionEpochDay: Int = 0,
): Egg {
    val egg = createEgg(
        slot = withSlot,
        eggIdShell = withEggIdShell.fakeEnc(),
        passwordShell = withPasswordShell.fakeEnc(),
        details = EggDetails(trashState = TrashState(trashed = withTrashed, deletionEpochDay = withDeletionEpochDay)),
    )
    withProteins.forEach { (slot, pair) -> egg.updateProtein(slot, pair.first.fakeEnc(), pair.second.fakeEnc()) }
    withYolk?.let { yolk ->
        egg.updateYolk(secret = yolk.secret.fakeEnc(), algorithm = yolk.algorithm, digits = yolk.digits, periodSeconds = yolk.periodSeconds)
    }
    return egg
}
