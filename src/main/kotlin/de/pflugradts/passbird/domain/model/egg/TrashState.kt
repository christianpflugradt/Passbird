package de.pflugradts.passbird.domain.model.egg

data class TrashState(val trashed: Boolean = false, val deletionEpochDay: Int = 0)
