package de.pflugradts.passbird.domain.service.password

import de.pflugradts.kotlinextensions.Option
import de.pflugradts.kotlinextensions.TryResult
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.slot.Slot
import de.pflugradts.passbird.domain.model.slot.Slots
import java.util.stream.Stream

interface PasswordService :
    EggQueries,
    ProteinQueries,
    CollectionViews,
    EggCommands,
    ProteinCommands,
    YolkCommands,
    FavoriteCommands {
    enum class EggNotExistsAction {
        DO_NOTHING,
        CREATE_ENTRY_NOT_EXISTS_EVENT,
    }
}

interface EggQueries {
    fun eggExists(eggIdShell: Shell, slot: Slot): Boolean
    fun eggExists(eggIdShell: Shell, eggNotExistsAction: PasswordService.EggNotExistsAction): Boolean
    fun proteinExists(eggIdShell: Shell, slot: Slot): Boolean
    fun viewNestStats(): NestStats
    fun viewNestStats(slot: Slot): NestStats
    fun viewPassword(eggIdShell: Shell): Option<Shell>
    fun viewYolk(eggIdShell: Shell): Option<YolkView>
    fun findAllEggIds(): Stream<Shell>
    fun findAllEggIds(slot: Slot): Stream<Shell>
}

interface ProteinQueries {
    fun viewProteinStructure(eggIdShell: Shell, slot: Slot): Option<Shell>
    fun viewProteinStructures(eggIdShell: Shell): Option<List<Option<Shell>>>
    fun viewProteinType(eggIdShell: Shell, slot: Slot): Option<Shell>
    fun viewProteinTypes(eggIdShell: Shell): Option<List<Option<Shell>>>
}

interface CollectionViews {
    fun viewFavorites(): Slots<Shell>
    fun viewFavoriteEntry(slot: Slot): Option<Shell>
    fun viewMemory(): Slots<Shell>
    fun viewMemoryEntry(slot: Slot): Option<Shell>
    fun viewTrash(): List<TrashEggView>
}

interface EggCommands {
    fun renameEgg(eggIdShell: Shell, newEggIdShell: Shell): TryResult<Unit>
    fun challengeEggId(shell: Shell)
    fun putEggs(eggs: Stream<ShellPair>): TryResult<Unit>
    fun putEgg(eggIdShell: Shell, passwordShell: Shell): TryResult<Unit>
    fun discardEgg(eggIdShell: Shell): TryResult<Unit>
    fun discardEggPermanently(eggIdShell: Shell): TryResult<Unit>
    fun cleanupTrash(onDiscarding: () -> Unit = {}): TryResult<Int>
    fun moveEgg(eggIdShell: Shell, targetSlot: Slot): TryResult<Unit>
    fun restoreEgg(eggIdShell: Shell): TryResult<RestoreEggResult>
}

interface ProteinCommands {
    fun putProtein(eggIdShell: Shell, slot: Slot, typeShell: Shell, structureShell: Shell): TryResult<Unit>
    fun putProteins(eggIdShell: Shell, proteins: List<ProteinEntry>): TryResult<Unit>
    fun discardProtein(eggIdShell: Shell, slot: Slot): TryResult<Unit>
}

interface YolkCommands {
    fun putYolk(eggIdShell: Shell, secretShell: Shell, algorithm: String, digits: Int, periodSeconds: Int): TryResult<Unit>
    fun discardYolk(eggIdShell: Shell): TryResult<Unit>
}

interface FavoriteCommands {
    fun putFavorite(slot: Slot, eggIdShell: Shell): TryResult<Unit>
    fun discardFavorite(slot: Slot): TryResult<Unit>
}

data class NestStats(
    val eggs: Int,
    val eggsWithYolks: Int,
    val eggsWithProteins: Int,
    val occupiedProteinSlots: Int,
    val assignedFavorites: Int,
)

data class YolkView(
    val secret: Shell,
    val algorithm: String,
    val digits: Int,
    val periodSeconds: Int,
)

data class TrashEggView(
    val eggId: Shell,
    val nestSlot: Slot,
    val deletionAgeDays: Int,
)

enum class RestoreEggResult {
    RESTORED,
    RESTORED_TO_DEFAULT,
    TARGET_CONFLICT,
    NOT_FOUND,
}
