package de.pflugradts.passbird.application.boot.launcher

import de.pflugradts.passbird.application.RunContext
import de.pflugradts.passbird.application.UserInterfaceAdapterPort
import de.pflugradts.passbird.application.boot.Bootable
import de.pflugradts.passbird.application.boot.main.ApplicationGraph
import de.pflugradts.passbird.application.boot.migration.MigrationGraph
import de.pflugradts.passbird.application.boot.setup.SetupGraph
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.process.migration.MigrationRequest
import de.pflugradts.passbird.application.process.migration.PreLaunchMigrationLocator
import de.pflugradts.passbird.application.toDirectory
import de.pflugradts.passbird.application.toFileName
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.transfer.Output
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.emptyOutput
import de.pflugradts.passbird.domain.model.transfer.Output.Companion.outputOf
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.DEFAULT
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.ERROR_MESSAGE
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.NEST
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.OPERATION_ABORTED
import de.pflugradts.passbird.domain.model.transfer.OutputFormatting.SPECIAL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.jar.JarInputStream

private const val UP_TO_DATE_MAX_AGE_DAYS = 7
private const val RECENT_MAX_AGE_DAYS = 29
private const val AGING_MAX_AGE_DAYS = 89

private val NEW_LINE = '\n'.toString()
private val TAB = '\t'.toString()
private val ESCAPE = Char(ESCAPE_CODE).toString()
private val BLUE = "$ESCAPE[38;5;39m"
private val YELLOW = "$ESCAPE[38;5;220m"
private val RED = "$ESCAPE[38;5;196m"
private val RESET = "$ESCAPE[0m"
private const val ESCAPE_CODE = 27
private const val COPYRIGHT = "\tCopyright 2020 - 2025 Christian Pflugradt"
private const val LICENSE = """${'\t'}This software is licensed under the Apache License, Version 2.0 (APLv2)
${'\t'}You may obtain a copy of the License at https://www.apache.org/licenses/LICENSE-2.0
"""
private const val SLOGAN = "\tguarding your digital nest with secure feathers"

class PassbirdLauncher(
    private val configuration: ReadableConfiguration,
    private val preLaunchMigrationLocator: PreLaunchMigrationLocator,
    private val runContext: RunContext,
    private val userInterfaceAdapterPort: UserInterfaceAdapterPort,
    private val systemOperation: SystemOperation,
    private val setupBoot: (RunContext) -> Unit = { SetupGraph(it).bootable.boot() },
    private val migrationBoot: (RunContext, MigrationRequest) -> Unit = { context, request ->
        MigrationGraph(context, request).bootable.boot()
    },
    private val applicationBoot: (RunContext) -> Unit = { ApplicationGraph(it).bootable.boot() },
) : Bootable {

    private val keyStoreLocation get() = configuration.adapter.keyStore.location
    private val ansiEscapeCodesEnabled get() = configuration.adapter.userInterface.ansiEscapeCodes.enabled

    override fun boot() {
        sendLicenseNotice()
        sendBanner()
        if (!keystoreExists()) {
            setupBoot(runContext)
        } else {
            preLaunchMigrationLocator.detect().let { migrationRequest ->
                if (migrationRequest.required) migrationBoot(runContext, migrationRequest) else applicationBoot(runContext)
            }
        }
    }

    private fun keystoreExists() = keyStoreLocation.isNotEmpty() &&
        systemOperation.exists(
            systemOperation.resolvePath(
                keyStoreLocation.toDirectory(),
                ReadableConfiguration.KEYSTORE_FILENAME.toFileName(),
            ),
        )

    private fun sendBanner() {
        userInterfaceAdapterPort.sendLineBreak()
        userInterfaceAdapterPort.send(outputOf(shellOf(if (ansiEscapeCodesEnabled) coloredBanner() else plainBanner())))
        userInterfaceAdapterPort.send(outputOf(shellOf("\t${javaClass.getPackage().implementationVersion}"), NEST), ageHint())
        userInterfaceAdapterPort.sendLineBreak()
        userInterfaceAdapterPort.send(outputOf(shellOf(SLOGAN), SPECIAL))
        userInterfaceAdapterPort.sendLineBreak()
    }

    private fun ageHint(): Output {
        val buildDate = manifestAttributes()?.getValue("Build-Date") ?: return emptyOutput()
        val age = ChronoUnit.DAYS.between(LocalDate.parse(buildDate, DateTimeFormatter.ofPattern("yyyy-MM-dd")), LocalDate.now())
        val (message, formatting) = when {
            age <= UP_TO_DATE_MAX_AGE_DAYS -> "This version is up to date." to DEFAULT
            age <= RECENT_MAX_AGE_DAYS -> "This version is $age days old. Perhaps there's a newer version?" to DEFAULT
            age <= AGING_MAX_AGE_DAYS -> "This version is $age days old. Perhaps there's a newer version?" to OPERATION_ABORTED
            else -> "This version is outdated." to ERROR_MESSAGE
        }
        return outputOf(shellOf(" | $message"), formatting)
    }

    private fun sendLicenseNotice() {
        userInterfaceAdapterPort.sendLineBreak()
        userInterfaceAdapterPort.send(outputOf(shellOf(COPYRIGHT)))
        userInterfaceAdapterPort.send(outputOf(shellOf(LICENSE)))
    }

    private fun plainBanner() = listOf(
        """                             ,_""",
        """    ______             _    >' )       _ """,
        """    | ___ \           | |   ( ( \     | |""",
        """    | |_/ /_ _ ___ ___| |__  _ _ __ __| |""",
        """    |  __/ _` / __/ __| '_ \| | '__/ _` |""",
        """    | | | (_| \__ \__ \ |_) | | | | (_| |""",
        """    \_|  \__,_|___/___/_.__/|_|_|  \__,_|""",
    ).joinToString(NEW_LINE, postfix = NEW_LINE).toByteArray()

    private fun coloredBanner() = listOf(
        """${BLUE}$TAB                         ,_""",
        """${TAB}______             _    $YELLOW>' )$BLUE       _ """,
        """$TAB| ___ \           | |   $RED( ( \$BLUE     | |""",
        """$TAB| |_/ /_ _ ___ ___| |__  _ _ __ __| |""",
        """$TAB|  __/ _` / __/ __| '_ \| | '__/ _` |""",
        """$TAB| | | (_| \__ \__ \ |_) | | | | (_| |""",
        """$TAB\_|  \__,_|___/___/_.__/|_|_|  \__,_|$RESET""",
    ).joinToString(NEW_LINE, prefix = NEW_LINE, postfix = NEW_LINE).toByteArray()
}

private fun manifestAttributes() = {}.javaClass.protectionDomain.codeSource.location
    ?.openStream()
    ?.use { stream -> JarInputStream(stream).manifest }
    ?.mainAttributes
