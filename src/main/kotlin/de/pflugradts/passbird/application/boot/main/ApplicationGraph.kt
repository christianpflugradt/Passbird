package de.pflugradts.passbird.application.boot.main

import de.pflugradts.passbird.adapter.clipboard.ClipboardGateway
import de.pflugradts.passbird.adapter.clipboard.ClipboardService
import de.pflugradts.passbird.adapter.exchange.FilePasswordExchange
import de.pflugradts.passbird.adapter.keystore.KeyStoreFactory
import de.pflugradts.passbird.adapter.keystore.KeyStoreService
import de.pflugradts.passbird.adapter.passwordtree.PasswordTreeFacade
import de.pflugradts.passbird.adapter.passwordtree.PasswordTreeReader
import de.pflugradts.passbird.adapter.passwordtree.PasswordTreeWriter
import de.pflugradts.passbird.adapter.userinterface.CommandLineInterfaceService
import de.pflugradts.passbird.adapter.userinterface.TerminalInputGateway
import de.pflugradts.passbird.adapter.userinterface.hotkey.GlobalHotkeyService
import de.pflugradts.passbird.application.ClipboardAdapterPort
import de.pflugradts.passbird.application.GlobalHotkeyAdapterPort
import de.pflugradts.passbird.application.KeyStoreAdapterPort
import de.pflugradts.passbird.application.RunContext
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.boot.Bootable
import de.pflugradts.passbird.application.commandhandling.CommandBus
import de.pflugradts.passbird.application.commandhandling.CommandExecutionTracker
import de.pflugradts.passbird.application.commandhandling.CommandHandlerBus
import de.pflugradts.passbird.application.commandhandling.CommandInputHandler
import de.pflugradts.passbird.application.commandhandling.InputHandler
import de.pflugradts.passbird.application.commandhandling.RememberedCommandMemory
import de.pflugradts.passbird.application.commandhandling.capabilities.CanListAvailableNests
import de.pflugradts.passbird.application.commandhandling.capabilities.CanPrintInfo
import de.pflugradts.passbird.application.commandhandling.factory.CommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.DiscardCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.FavoriteCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.ListCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.MemoryCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.NestCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.ProteinCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.SetCommandFactory
import de.pflugradts.passbird.application.commandhandling.factory.YolkCommandFactory
import de.pflugradts.passbird.application.commandhandling.handler.ChangeMasterPasswordCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.CommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.ExportCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.HelpCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.ImportCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.ListCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.QuitCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.RepeatLastCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.SetInfoCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.CustomSetCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.DiscardCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.GetCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.OneTimeSetCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.RenameCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.SetCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.UseCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.ViewCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.egg.ViewTrashCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.AddFavoriteCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.DiscardFavoriteCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.FavoriteInfoCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.GetFavoriteCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.UseFavoriteCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.favorite.ViewFavoriteCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.memory.GetMemoryCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.memory.MemoryInfoCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.memory.UseMemoryCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.memory.ViewMemoryCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.AddNestCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.DiscardNestCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.MoveNestCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.MoveToNestCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.SwitchNestCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.nest.ViewNestCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.DiscardProteinCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.GetProteinCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.GuidedSetProteinCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.ProteinInfoCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.SetProteinCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.ViewProteinStructuresCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.protein.ViewProteinTypesCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.yolk.DiscardYolkCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.yolk.SetYolkCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.yolk.ViewYolkCommandHandler
import de.pflugradts.passbird.application.commandhandling.handler.yolk.YolkInfoCommandHandler
import de.pflugradts.passbird.application.configuration.ConfigurationFactory
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.eventhandling.ApplicationEventHandler
import de.pflugradts.passbird.application.eventhandling.PassbirdEventRegistry
import de.pflugradts.passbird.application.eventhandling.ProteinEventOutputControl
import de.pflugradts.passbird.application.exchange.ExchangeFactory
import de.pflugradts.passbird.application.exchange.ImportExportService
import de.pflugradts.passbird.application.exchange.PasswordImportExportService
import de.pflugradts.passbird.application.passwordtree.PasswordTreeEnvelope
import de.pflugradts.passbird.application.passwordtree.PasswordTreePayloadReader
import de.pflugradts.passbird.application.passwordtree.PasswordTreePayloadWriter
import de.pflugradts.passbird.application.process.Finalizer
import de.pflugradts.passbird.application.process.Initializer
import de.pflugradts.passbird.application.process.backup.BackupManager
import de.pflugradts.passbird.application.process.exchange.ExportFileChecker
import de.pflugradts.passbird.application.process.hotkey.GlobalHotkeyStartupChecker
import de.pflugradts.passbird.application.process.inactivity.InactivityHandler
import de.pflugradts.passbird.application.process.inactivity.InactivityHandlerScheduler
import de.pflugradts.passbird.application.process.inactivity.InactivityTerminationSignal
import de.pflugradts.passbird.application.process.password.TrashCleanup
import de.pflugradts.passbird.application.security.CryptoProviderFactory
import de.pflugradts.passbird.application.security.KeyStoreAuthenticationService
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.application.yolk.LiveYolkView
import de.pflugradts.passbird.domain.service.eventhandling.DomainEventHandler
import de.pflugradts.passbird.domain.service.eventhandling.EventHandler
import de.pflugradts.passbird.domain.service.eventhandling.EventRegistry
import de.pflugradts.passbird.domain.service.nest.NestService
import de.pflugradts.passbird.domain.service.nest.NestStateMoveService
import de.pflugradts.passbird.domain.service.nest.NestStateMover
import de.pflugradts.passbird.domain.service.nest.NestStateView
import de.pflugradts.passbird.domain.service.nest.NestingGroundService
import de.pflugradts.passbird.domain.service.password.DiscardPasswordService
import de.pflugradts.passbird.domain.service.password.FavoritePasswordService
import de.pflugradts.passbird.domain.service.password.MemoryUpdateControl
import de.pflugradts.passbird.domain.service.password.MovePasswordService
import de.pflugradts.passbird.domain.service.password.PasswordFacade
import de.pflugradts.passbird.domain.service.password.PasswordService
import de.pflugradts.passbird.domain.service.password.PutPasswordService
import de.pflugradts.passbird.domain.service.password.RenamePasswordService
import de.pflugradts.passbird.domain.service.password.ViewPasswordService
import de.pflugradts.passbird.domain.service.password.encryption.CryptoProvider
import de.pflugradts.passbird.domain.service.password.provider.PasswordProvider
import de.pflugradts.passbird.domain.service.password.provider.RandomPasswordProvider
import de.pflugradts.passbird.domain.service.password.tree.EggRepository
import de.pflugradts.passbird.domain.service.password.tree.NestingGround
import de.pflugradts.passbird.domain.service.password.tree.PasswordTreeAdapterPort
import de.pflugradts.passbird.domain.service.password.tree.PasswordTreeSyncService

class ApplicationGraph(
    val runContext: RunContext,
    private val cryptoProviderOverride: CryptoProvider? = null,
) {
    private val systemOperation by lazy { SystemOperation() }
    private val configurationFactory by lazy { ConfigurationFactory(systemOperation, runContext) }
    val configuration: ReadableConfiguration by lazy { configurationFactory.loadConfiguration() }
    val keyStoreAdapterPort: KeyStoreAdapterPort by lazy { KeyStoreService(systemOperation, KeyStoreFactory()) }
    private val inactivityTerminationSignal by lazy { InactivityTerminationSignal() }
    val userInterfaceAdapterPort: UserInterfaceAdapterPort by lazy {
        CommandLineInterfaceService(TerminalInputGateway(), configuration, inactivityTerminationSignal)
    }
    private val keyStoreAuthenticationService by lazy {
        KeyStoreAuthenticationService(
            configuration = configuration,
            keyStoreAdapterPort = keyStoreAdapterPort,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            systemOperation = systemOperation,
        )
    }
    private val cryptoProvider: CryptoProvider by lazy {
        cryptoProviderOverride ?: CryptoProviderFactory(keyStoreAuthenticationService, systemOperation).createCryptoProvider()
    }
    private val proteinEventOutputControl by lazy { ProteinEventOutputControl() }
    val eventHandlers: Set<EventHandler> by lazy {
        setOf(
            ApplicationEventHandler(cryptoProvider, userInterfaceAdapterPort, proteinEventOutputControl),
            DomainEventHandler { resolveEggRepository() },
        )
    }
    val eventRegistry: EventRegistry by lazy { PassbirdEventRegistry(eventHandlers) }
    private val nestStateMover: NestStateMover by lazy { NestStateMoveService { resolveEggRepository() } }
    private val passwordTreeEnvelope by lazy { PasswordTreeEnvelope() }
    private val passwordTreePayloadReader by lazy { PasswordTreePayloadReader(configuration, systemOperation) }
    private val passwordTreeReader by lazy {
        PasswordTreeReader(
            systemOperation = systemOperation,
            configuration = configuration,
            cryptoProvider = cryptoProvider,
            passwordTreeEnvelope = passwordTreeEnvelope,
            passwordTreePayloadReader = passwordTreePayloadReader,
        )
    }
    private val passwordTreePayloadWriter by lazy { PasswordTreePayloadWriter() }
    private val passwordTreeWriter by lazy {
        PasswordTreeWriter(
            systemOperation = systemOperation,
            configuration = configuration,
            cryptoProvider = cryptoProvider,
            passwordTreeEnvelope = passwordTreeEnvelope,
            passwordTreePayloadWriter = passwordTreePayloadWriter,
        )
    }
    val passwordTreeAdapterPort: PasswordTreeAdapterPort by lazy { PasswordTreeFacade(passwordTreeReader, passwordTreeWriter) }
    private val passwordTreeSyncService by lazy { PasswordTreeSyncService { resolveEggRepository() } }
    private val nestingGroundService by lazy {
        NestingGroundService(
            passwordTreeAdapterPort = passwordTreeAdapterPort,
            passwordTreeSyncService = passwordTreeSyncService,
            eventRegistry = eventRegistry,
            nestStateMover = nestStateMover,
        )
    }
    val nestStateView: NestStateView get() = nestingGroundService
    private val eggRepository: EggRepository by lazy {
        NestingGround(
            eggIdMemoryEnabled = configuration.domain.eggIdMemory.enabled,
            passwordTreeAdapterPort = passwordTreeAdapterPort,
            nestStateView = nestStateView,
            eventRegistry = eventRegistry,
        )
    }
    val nestService: NestService get() = nestingGroundService
    private val canListAvailableNests by lazy { CanListAvailableNests(nestService) }
    private val canPrintInfo by lazy { CanPrintInfo() }
    val clipboardAdapterPort: ClipboardAdapterPort by lazy { ClipboardService(ClipboardGateway(), configuration) }
    private val commandExecutionTracker by lazy { CommandExecutionTracker() }
    private val backupManager by lazy {
        BackupManager(
            configuration = configuration,
            runContext = runContext,
            systemOperation = systemOperation,
            cryptoProvider = cryptoProvider,
            passwordTreeEnvelope = passwordTreeEnvelope,
            passwordTreeAdapterPort = passwordTreeAdapterPort,
        )
    }
    val finalizers: Set<Finalizer> by lazy { setOf(backupManager) }
    val globalHotkeyAdapterPort: GlobalHotkeyAdapterPort by lazy {
        GlobalHotkeyService(backend = configuration.application.flow.globalHotkey.backend)
    }
    private val exchangeFactory by lazy { ExchangeFactory { FilePasswordExchange(systemOperation, runContext) } }
    private val memoryUpdateControl by lazy { MemoryUpdateControl() }
    private val discardPasswordService by lazy {
        DiscardPasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = memoryUpdateControl,
            trashRetentionDaysSupplier = { configuration.application.trash.retentionDays },
            nestService = nestService,
            currentEpochDaySupplier = ::currentEpochDay,
        )
    }
    private val favoritePasswordService by lazy {
        FavoritePasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = memoryUpdateControl,
        )
    }
    private val movePasswordService by lazy {
        MovePasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = memoryUpdateControl,
        )
    }
    private val putPasswordService by lazy {
        PutPasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = memoryUpdateControl,
            nestService = nestService,
        )
    }
    private val renamePasswordService by lazy {
        RenamePasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = memoryUpdateControl,
        )
    }
    private val viewPasswordService by lazy {
        ViewPasswordService(
            cryptoProvider = cryptoProvider,
            eggRepository = eggRepository,
            eventRegistry = eventRegistry,
            memoryUpdateControl = memoryUpdateControl,
        )
    }
    val passwordService: PasswordService by lazy {
        PasswordFacade(
            favoritePasswordService = favoritePasswordService,
            putPasswordService = putPasswordService,
            viewPasswordService = viewPasswordService,
            discardPasswordService = discardPasswordService,
            renamePasswordService = renamePasswordService,
            movePasswordService = movePasswordService,
            currentEpochDaySupplier = ::currentEpochDay,
        )
    }
    val importExportService: ImportExportService by lazy {
        PasswordImportExportService(
            exchangeFactory = exchangeFactory,
            passwordService = passwordService,
            nestService = nestService,
            eventRegistry = eventRegistry,
        )
    }
    private val commandFactory by lazy {
        CommandFactory(
            discardCommandFactory = DiscardCommandFactory(),
            favoriteCommandFactory = FavoriteCommandFactory(),
            listCommandFactory = ListCommandFactory(),
            memoryCommandFactory = MemoryCommandFactory(),
            nestCommandFactory = NestCommandFactory(),
            proteinCommandFactory = ProteinCommandFactory(),
            setCommandFactory = SetCommandFactory(),
            yolkCommandFactory = YolkCommandFactory(),
        )
    }
    private val rememberedCommandMemory by lazy { RememberedCommandMemory() }
    private val liveYolkView by lazy {
        LiveYolkView(
            configuration = configuration,
            clipboardAdapterPort = clipboardAdapterPort,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
            systemOperation = systemOperation,
        )
    }
    val passwordProvider: PasswordProvider by lazy { RandomPasswordProvider() }
    val commandHandlers: Set<CommandHandler> by lazy {
        setOf(
            AddFavoriteCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
            AddNestCommandHandler(nestService, userInterfaceAdapterPort, commandExecutionTracker),
            MoveToNestCommandHandler(
                canListAvailableNests = canListAvailableNests,
                nestService = nestService,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            CustomSetCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            OneTimeSetCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                passwordProvider = passwordProvider,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            ChangeMasterPasswordCommandHandler(
                keyStoreAdapterPort = keyStoreAdapterPort,
                keyStoreAuthenticationService = keyStoreAuthenticationService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            DiscardCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            DiscardFavoriteCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
            DiscardNestCommandHandler(
                nestService = nestService,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            MoveNestCommandHandler(nestService, userInterfaceAdapterPort, commandExecutionTracker),
            DiscardProteinCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            ExportCommandHandler(
                canListAvailableNests = canListAvailableNests,
                configuration = configuration,
                importExportService = importExportService,
                nestService = nestService,
                passwordProvider = passwordProvider,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            FavoriteInfoCommandHandler(canPrintInfo, userInterfaceAdapterPort),
            GetFavoriteCommandHandler(
                passwordService = passwordService,
                clipboardAdapterPort = clipboardAdapterPort,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            GetCommandHandler(
                passwordService = passwordService,
                clipboardAdapterPort = clipboardAdapterPort,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            GetMemoryCommandHandler(
                passwordService = passwordService,
                clipboardAdapterPort = clipboardAdapterPort,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            GetProteinCommandHandler(
                passwordService = passwordService,
                clipboardAdapterPort = clipboardAdapterPort,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            GuidedSetProteinCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                proteinEventOutputControl = proteinEventOutputControl,
                commandExecutionTracker = commandExecutionTracker,
            ),
            HelpCommandHandler(
                canPrintInfo = canPrintInfo,
                nestService = nestService,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
            ),
            ImportCommandHandler(
                configuration = configuration,
                importExportService = importExportService,
                nestService = nestService,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            ListCommandHandler(nestService, passwordService, userInterfaceAdapterPort),
            MemoryInfoCommandHandler(canPrintInfo, userInterfaceAdapterPort),
            ProteinInfoCommandHandler(canPrintInfo, userInterfaceAdapterPort),
            QuitCommandHandler(finalizers, userInterfaceAdapterPort, systemOperation),
            RepeatLastCommandHandler(
                inputHandlerProvider = { resolveInputHandler() },
                rememberedCommandMemory = rememberedCommandMemory,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            RenameCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
            SetCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                passwordProvider = passwordProvider,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            SetInfoCommandHandler(canPrintInfo, configuration, userInterfaceAdapterPort),
            SetProteinCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            UseCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                clipboardAdapterPort = clipboardAdapterPort,
                globalHotkeyAdapterPort = globalHotkeyAdapterPort,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                registerInteraction = { resolveInactivityHandler().registerInteraction() },
                liveYolkView = liveYolkView,
                commandExecutionTracker = commandExecutionTracker,
            ),
            SwitchNestCommandHandler(nestService, userInterfaceAdapterPort, commandExecutionTracker),
            UseFavoriteCommandHandler(
                inputHandler = { resolveInputHandler() },
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
                memoryUpdateControl = memoryUpdateControl,
                updateOnFavoriteUse = configuration.domain.eggIdMemory.updateOnFavoriteUse,
            ),
            UseMemoryCommandHandler(
                inputHandler = { resolveInputHandler() },
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            ViewCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
            ViewFavoriteCommandHandler(canPrintInfo, passwordService, userInterfaceAdapterPort),
            ViewMemoryCommandHandler(canPrintInfo, passwordService, userInterfaceAdapterPort),
            ViewNestCommandHandler(
                canPrintInfo = canPrintInfo,
                canListAvailableNests = canListAvailableNests,
                nestService = nestService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
            ),
            ViewProteinStructuresCommandHandler(
                canPrintInfo = canPrintInfo,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            ViewProteinTypesCommandHandler(
                canPrintInfo = canPrintInfo,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            YolkInfoCommandHandler(canPrintInfo, userInterfaceAdapterPort),
            ViewYolkCommandHandler(
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                liveYolkView = liveYolkView,
                commandExecutionTracker = commandExecutionTracker,
            ),
            ViewTrashCommandHandler(
                configuration = configuration,
                nestService = nestService,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            SetYolkCommandHandler(
                configuration = configuration,
                passwordService = passwordService,
                userInterfaceAdapterPort = userInterfaceAdapterPort,
                commandExecutionTracker = commandExecutionTracker,
            ),
            DiscardYolkCommandHandler(passwordService, userInterfaceAdapterPort, commandExecutionTracker),
        )
    }
    private val commandBus: CommandBus by lazy { CommandHandlerBus(commandHandlers) }
    val inputHandler: InputHandler by lazy {
        CommandInputHandler(
            commandBus = commandBus,
            commandFactory = commandFactory,
            rememberedCommandMemory = rememberedCommandMemory,
            commandExecutionTracker = commandExecutionTracker,
        )
    }
    private val inactivityHandler by lazy {
        InactivityHandler(
            commandBus = commandBus,
            configuration = configuration,
            inactivityTerminationSignal = inactivityTerminationSignal,
            systemOperation = systemOperation,
        )
    }
    private val exportFileChecker by lazy {
        ExportFileChecker(
            configuration = configuration,
            runContext = runContext,
            systemOperation = systemOperation,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
        )
    }
    private val globalHotkeyStartupChecker by lazy {
        GlobalHotkeyStartupChecker(
            configuration = configuration,
            globalHotkeyAdapterPort = globalHotkeyAdapterPort,
            systemOperation = systemOperation,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
        )
    }
    private val inactivityHandlerScheduler by lazy { InactivityHandlerScheduler(configuration, inactivityHandler) }
    private val trashCleanup by lazy { TrashCleanup(passwordService, userInterfaceAdapterPort) }
    val initializers: Set<Initializer> by lazy {
        setOf(
            globalHotkeyStartupChecker,
            exportFileChecker,
            trashCleanup,
            inactivityHandlerScheduler,
        )
    }
    private val passbirdApplication by lazy {
        PassbirdApplication(
            inactivityHandler = inactivityHandler,
            initializers = initializers,
            inputHandler = inputHandler,
            nestService = nestService,
            runContext = runContext,
            userInterfaceAdapterPort = userInterfaceAdapterPort,
        )
    }
    val bootable: Bootable get() = passbirdApplication

    private fun resolveEggRepository() = eggRepository

    private fun resolveInputHandler() = inputHandler

    private fun resolveInactivityHandler() = inactivityHandler

    private fun currentEpochDay() = java.time.LocalDate.now(systemOperation.clock).toEpochDay().toInt()
}
