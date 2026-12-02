package de.pflugradts.passbird.application.boot.launcher

import de.pflugradts.passbird.application.RunContext
import de.pflugradts.passbird.application.boot.main.ApplicationGraph
import de.pflugradts.passbird.application.boot.migration.MigrationGraph
import de.pflugradts.passbird.application.boot.setup.SetupGraph
import de.pflugradts.passbird.application.process.migration.MigrationRequest

data class LaunchBoots(
    val setup: (RunContext) -> Unit = { SetupGraph(it).bootable.boot() },
    val migration: (RunContext, MigrationRequest) -> Unit = { context, request ->
        MigrationGraph(context, request).bootable.boot()
    },
    val application: (RunContext) -> Unit = { ApplicationGraph(it).bootable.boot() },
)
