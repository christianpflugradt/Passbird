package de.pflugradts.passbird.domain.service.password

data class PasswordServices(
    val favorite: FavoritePasswordService,
    val put: PutPasswordService,
    val view: ViewPasswordService,
    val discard: DiscardPasswordService,
    val rename: RenamePasswordService,
    val move: MovePasswordService,
)
