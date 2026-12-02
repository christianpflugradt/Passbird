package de.pflugradts.passbird.domain.service.password

class TrashRetention(
    private val retentionDaysSupplier: () -> Int,
    private val currentEpochDaySupplier: () -> Int,
) {
    fun thresholdEpochDay() = currentEpochDaySupplier() - retentionDaysSupplier()
}
