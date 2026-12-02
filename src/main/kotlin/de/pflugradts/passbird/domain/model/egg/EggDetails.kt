package de.pflugradts.passbird.domain.model.egg

import de.pflugradts.kotlinextensions.MutableOption
import de.pflugradts.kotlinextensions.MutableOption.Companion.mutableOptionOf

data class EggDetails(
    val proteins: List<MutableOption<Protein>> = emptyProteins(),
    val yolk: MutableOption<Yolk> = mutableOptionOf(),
    val trashState: TrashState = TrashState(),
)
