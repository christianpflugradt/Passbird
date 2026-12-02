package de.pflugradts.passbird.application.boot.migration

import de.pflugradts.passbird.adapter.keystore.KeyStoreFactory
import de.pflugradts.passbird.adapter.keystore.KeyStoreService
import de.pflugradts.passbird.adapter.userinterface.CommandLineInterfaceService
import de.pflugradts.passbird.adapter.userinterface.TerminalInputGateway
import de.pflugradts.passbird.application.KeyStoreAdapterPort
import de.pflugradts.passbird.application.RunContext
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.boot.Bootable
import de.pflugradts.passbird.application.configuration.ConfigurationFactory
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.process.migration.AuthenticatedMigrationDetector
import de.pflugradts.passbird.application.process.migration.AuthenticatedMigrationLocator
import de.pflugradts.passbird.application.process.migration.Migration
import de.pflugradts.passbird.application.process.migration.MigrationAuthenticationService
import de.pflugradts.passbird.application.process.migration.MigrationRequest
import de.pflugradts.passbird.application.process.migration.MigrationRunner
import de.pflugradts.passbird.application.util.SystemOperation

class MigrationGraph(
    val runContext: RunContext,
    val migrationRequest: MigrationRequest = MigrationRequest.empty(),
) {
    val authenticatedMigrationDetectors: Set<AuthenticatedMigrationDetector> = emptySet()
    private val authenticatedMigrationLocator by lazy { AuthenticatedMigrationLocator(authenticatedMigrationDetectors) }
    private val systemOperation by lazy { SystemOperation() }
    private val configurationFactory by lazy { ConfigurationFactory(systemOperation, runContext) }
    val configuration: ReadableConfiguration by lazy { configurationFactory.loadConfiguration() }
    private val keyStoreFactory by lazy { KeyStoreFactory() }
    private val keyStoreService by lazy { KeyStoreService(systemOperation, keyStoreFactory) }
    val keyStoreAdapterPort: KeyStoreAdapterPort by lazy { keyStoreService }
    val userInterfaceAdapterPort: UserInterfaceAdapterPort by lazy {
        CommandLineInterfaceService(TerminalInputGateway(), configuration)
    }
    private val migrationAuthenticationService by lazy {
        MigrationAuthenticationService(
            configuration = configuration,
            keyStoreAdapterPort = keyStoreAdapterPort,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            systemOperation = systemOperation,
        )
    }
    val migrations: Set<Migration> = emptySet()
    private val migrationRunner by lazy { MigrationRunner(migrations) }
    private val passbirdMigration by lazy {
        PassbirdMigration(
            authenticatedMigrationLocator = authenticatedMigrationLocator,
            migrationAuthenticationService = migrationAuthenticationService,
            migrationRequest = migrationRequest,
            migrationRunner = migrationRunner,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            systemOperation = systemOperation,
        )
    }
    val bootable: Bootable get() = passbirdMigration
}
