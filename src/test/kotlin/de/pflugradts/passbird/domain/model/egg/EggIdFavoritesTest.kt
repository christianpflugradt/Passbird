package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.fakeDec
import de.pflugradts.passbird.domain.model.shell.fakeEnc
import de.pflugradts.passbird.domain.model.slot.Slot
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse

class EggIdFavoritesTest {

    // @verifies REQ-0056
    @Test
    fun `should point every matching favorite slot to the new eggId on rename`() {
        // given
        val favorites = EggIdFavorites().apply {
            assign(Slot.S1, shellOf("old").fakeEnc())
            assign(Slot.S2, shellOf("other").fakeEnc())
            assign(Slot.S3, shellOf("old").fakeEnc())
        }

        // when
        favorites.rename(shellOf("old").fakeEnc(), shellOf("new").fakeEnc())

        // then
        expectThat(favorites[Slot.S1].get().fakeDec()) isEqualTo shellOf("new")
        expectThat(favorites[Slot.S2].get().fakeDec()) isEqualTo shellOf("other")
        expectThat(favorites[Slot.S3].get().fakeDec()) isEqualTo shellOf("new")
        expectThat(favorites[Slot.S4].isPresent).isFalse()
    }
}
