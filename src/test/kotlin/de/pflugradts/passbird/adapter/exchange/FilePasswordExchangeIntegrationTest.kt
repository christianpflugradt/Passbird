package de.pflugradts.passbird.adapter.exchange

import de.pflugradts.passbird.INTEGRATION
import de.pflugradts.passbird.application.PassbirdRunContext
import de.pflugradts.passbird.application.PasswordInfo
import de.pflugradts.passbird.application.PasswordYolkInfo
import de.pflugradts.passbird.application.configuration.ReadableConfiguration
import de.pflugradts.passbird.application.toDirectory
import de.pflugradts.passbird.application.util.SystemOperation
import de.pflugradts.passbird.application.yolk.TotpGenerator
import de.pflugradts.passbird.application.yolk.YolkInputParser
import de.pflugradts.passbird.domain.model.nest.Nest.Companion.createNest
import de.pflugradts.passbird.domain.model.shell.Shell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.emptyShell
import de.pflugradts.passbird.domain.model.shell.Shell.Companion.shellOf
import de.pflugradts.passbird.domain.model.shell.ShellPair
import de.pflugradts.passbird.domain.model.slot.Slot
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.contains
import strikt.assertions.isEqualTo
import strikt.assertions.isFalse
import strikt.assertions.isTrue
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@Tag(INTEGRATION)
class FilePasswordExchangeIntegrationTest {
    private val home = Files.createTempDirectory("passbird-exchange")
    private val password = "correct horse battery staple".toCharArray()
    private val exchange = FilePasswordExchange(SystemOperation(), PassbirdRunContext(home.toString().toDirectory(), Slot.DEFAULT))
    private val exchangeFile = home.resolve(ReadableConfiguration.EXCHANGE_FILENAME)

    @AfterEach
    fun cleanup() {
        home.toFile().deleteRecursively()
    }

    // @verifies REQ-0028
    @Test
    fun exportsAesEncryptedCsvZipAndRestoresData() {
        val info = PasswordInfo(
            ShellPair(shellOf("email"), shellOf("SecretPassword")),
            List(Slot.entries.size) { index ->
                if (index ==
                    Slot.S2.index()
                ) {
                    ShellPair(shellOf("username"), shellOf("alice"))
                } else {
                    ShellPair(emptyShell(), emptyShell())
                }
            },
            yolk(secret = "JBSWY3DPEHPK3PXP", algorithm = "SHA256", digits = 8, period = 45),
        )
        val workInfo = info.copy(
            first = ShellPair(shellOf("email"), shellOf("WorkPassword")),
            yolk = yolk(secret = "KRUGS4ZANFZSAYJA", algorithm = "SHA1", digits = 6, period = 30),
        )
        val data = mapOf(
            createNest(shellOf("personal"), Slot.DEFAULT) to listOf(info),
            createNest(shellOf("work"), Slot.S2) to listOf(workInfo),
        )

        expectThat(exchange.send(data, password).failure).isFalse()

        val zip = ZipFile(exchangeFile.toFile(), password)
        expectThat(zip.isEncrypted).isTrue()
        expectThat(zip.fileHeaders.map { it.fileName }).contains("manifest.txt", "nests.csv", "eggs.csv", "proteins.csv", "yolks.csv")
        expectThat(zip.fileHeaders.map { it.encryptionMethod }.toSet()) isEqualTo setOf(EncryptionMethod.AES)
        expectThat(zip.fileHeaders.map { it.aesExtraDataRecord?.aesKeyStrength }.toSet()) isEqualTo setOf(AesKeyStrength.KEY_STRENGTH_256)
        expectThat(home.toFile().list()?.toSet()) isEqualTo setOf(ReadableConfiguration.EXCHANGE_FILENAME)
        expectThat(exchange.receive(password).getOrNull()) isEqualTo data
    }

    // @verifies REQ-0094
    @Test
    fun exportsDecodedYolkSecretsAsCanonicalBase32AndRestoresTheirRawBytes() {
        val parsed = YolkInputParser().parse(shellOf("otpauth://totp/example?secret=mzxw6ytboi======&algorithm=SHA256&digits=8&period=45"))
        val yolk =
            PasswordYolkInfo(
                secret = parsed.secret,
                algorithm = parsed.algorithm,
                digits = parsed.digits,
                periodSeconds = parsed.periodSeconds,
            )
        val data = mapOf(
            createNest(shellOf("personal"), Slot.DEFAULT) to listOf(
                PasswordInfo(ShellPair(shellOf("email"), shellOf("SecretPassword")), emptyProteins(), yolk),
            ),
        )

        expectThat(exchange.send(data, password).failure).isFalse()

        expectThat(decryptedEntries().getValue("yolks.csv")) isEqualTo
            """"egg_id","nest_slot","secret","algorithm","digits","period"$LF""" +
            """"email","0","MZXW6YTBOI","SHA256","8","45"$LF"""
        val restored = exchange.receive(password).getOrNull()
        expectThat(restored) isEqualTo data
        val restoredYolk = restored!!.values.single().single().yolk!!
        val generator = TotpGenerator(Clock.fixed(Instant.ofEpochSecond(1_700_000_000), ZoneOffset.UTC))
        expectThat(
            generator.generate(
                secret = restoredYolk.secret.toByteArray(),
                algorithm = restoredYolk.algorithm,
                digits = restoredYolk.digits,
                periodSeconds = restoredYolk.periodSeconds,
            ),
        ) isEqualTo
            generator.generate(
                secret = yolk.secret.toByteArray(),
                algorithm = yolk.algorithm,
                digits = yolk.digits,
                periodSeconds = yolk.periodSeconds,
            )
    }

    // @verifies REQ-0093
    @Test
    fun exportsOnlyStoredProteinsAndDeployedNests() {
        val data = linkedMapOf(
            createNest(shellOf("personal"), Slot.DEFAULT) to listOf(
                PasswordInfo(
                    ShellPair(shellOf("email"), shellOf("SecretPassword")),
                    List(Slot.entries.size) { slot ->
                        if (slot == Slot.S2.index()) {
                            ShellPair(shellOf("username"), shellOf("alice"))
                        } else {
                            ShellPair(emptyShell(), emptyShell())
                        }
                    },
                ),
                PasswordInfo(
                    ShellPair(shellOf("empty"), shellOf("OtherPassword")),
                    List(Slot.entries.size) { ShellPair(emptyShell(), emptyShell()) },
                ),
            ),
            createNest(shellOf("work"), Slot.S2) to emptyList(),
        )

        expectThat(exchange.send(data, password).failure).isFalse()

        expectThat(decryptedEntries()) isEqualTo mapOf(
            "manifest.txt" to
                """format=passbird-export${LF}version=1${LF}encryption=zip-aes-256$LF""" +
                """files=nests.csv,eggs.csv,proteins.csv,yolks.csv$LF""",
            "nests.csv" to """"nest_slot","nest_name"$LF""" + """"0","personal"$LF"2","work"$LF""",
            "eggs.csv" to
                """"egg_id","nest_slot","password"$LF""" +
                """"email","0","SecretPassword"$LF"empty","0","OtherPassword"$LF""",
            "proteins.csv" to
                """"egg_id","nest_slot","slot","type","structure"$LF""" +
                """"email","0","2","username","alice"$LF""",
            "yolks.csv" to
                """"egg_id","nest_slot","secret","algorithm","digits","period"$LF""",
        )
        expectThat(exchange.receive(password).getOrNull()) isEqualTo data
    }

    // @verifies REQ-0029
    @Test
    fun importsLegacyBlankProteinRowsAsEmptySlots() {
        writeArchive(
            baseEntries().entries.map { (name, content) ->
                if (name == "proteins.csv") {
                    name to """egg_id,nest_slot,slot,type,structure${LF}email,0,0,,${LF}email,0,2,,$LF"""
                } else {
                    name to content
                }
            },
        )

        expectThat(exchange.receive(password).getOrNull()) isEqualTo mapOf(
            createNest(shellOf("home"), Slot.DEFAULT) to listOf(
                PasswordInfo(
                    ShellPair(shellOf("email"), shellOf("password")),
                    List(Slot.entries.size) { ShellPair(emptyShell(), emptyShell()) },
                ),
            ),
        )
    }

    // @verifies REQ-0099
    @Test
    fun rejectsImportWithInvalidNestName() {
        listOf("my nest", "1nest", "nest!").forEach { invalidName ->
            writeArchive(
                baseEntries().entries.map { (name, content) ->
                    if (name == "nests.csv") name to """nest_slot,nest_name${LF}0,"$invalidName"$LF""" else name to content
                },
            )

            expectThat(exchange.receive(password).failure).isTrue()
        }
    }

    // @verifies REQ-0099
    @Test
    fun rejectsImportWithInvalidProteinType() {
        listOf("my type", "1type", "type!").forEach { invalidType ->
            writeArchive(
                baseEntries().entries.map { (name, content) ->
                    if (name == "proteins.csv") {
                        name to """egg_id,nest_slot,slot,type,structure${LF}email,0,0,"$invalidType",value$LF"""
                    } else {
                        name to content
                    }
                },
            )

            expectThat(exchange.receive(password).failure).isTrue()
        }
    }

    // @verifies REQ-0029
    @Test
    fun rejectsIncorrectZipPassword() {
        exchange.send(emptyMap(), password)

        expectThat(exchange.receive("wrong password".toCharArray()).failure).isTrue()
    }

    @Test
    fun rejectsEmptyExportAndImportPasswords() {
        expectThat(exchange.send(emptyMap(), charArrayOf()).failure).isTrue()
        expectThat(exchange.receive(charArrayOf()).failure).isTrue()
    }

    // @verifies REQ-0029, REQ-0096
    @Test
    fun rejectsPlainMixedAndNonAes256Archives() {
        val entries = baseEntries().entries.map { it.toPair() }

        writeArchive(entries) { isEncryptFiles = false }
        expectThat(exchange.receive(password).failure).isTrue()

        writeArchive(entries) { isEncryptFiles = fileNameInZip != "eggs.csv" }
        expectThat(exchange.receive(password).failure).isTrue()

        writeArchive(entries) { aesKeyStrength = AesKeyStrength.KEY_STRENGTH_128 }
        expectThat(exchange.receive(password).failure).isTrue()

        writeArchive(entries) { encryptionMethod = EncryptionMethod.ZIP_STANDARD }
        expectThat(exchange.receive(password).failure).isTrue()
    }

    // @verifies REQ-0029
    @Test
    fun rejectsArchivesWithInvalidStructure() {
        listOf(
            baseEntries() - "manifest.txt",
            baseEntries() + ("manifest.txt" to "format=unsupported\n"),
            baseEntries() - "nests.csv",
            baseEntries() + ("nests.csv" to "wrong,header\n"),
            baseEntries() + ("nests.csv" to """nest_slot,nest_name${LF}0,home${LF}0,work$LF"""),
            baseEntries() + ("nests.csv" to "nest_slot,nest_name\n10,home\n"),
            baseEntries() + ("eggs.csv" to "egg_id,nest_slot,password\n,0,password\n"),
            baseEntries() + ("eggs.csv" to "egg_id,nest_slot,password\nemail,1,password\n"),
            baseEntries() + ("eggs.csv" to """egg_id,nest_slot,password${LF}email,0,password${LF}email,0,other$LF"""),
            baseEntries() + ("proteins.csv" to "egg_id,nest_slot,slot,type,structure\nmissing,0,0,type,structure\n"),
            baseEntries() + ("proteins.csv" to "egg_id,nest_slot,slot,type,structure\nemail,0,0,type,\n"),
            baseEntries() +
                ("proteins.csv" to """egg_id,nest_slot,slot,type,structure${LF}email,0,0,type,structure${LF}email,0,0,other,value$LF"""),
            baseEntries() + ("proteins.csv" to "egg_id,nest_slot,slot,type,structure\nemail,0,10,type,structure\n"),
            baseEntries() + ("yolks.csv" to "egg_id,nest_slot,secret,algorithm,digits,period\nmissing,0,secret,SHA1,6,30\n"),
            baseEntries() +
                (
                    "yolks.csv" to
                        """egg_id,nest_slot,secret,algorithm,digits,period${LF}email,0,secret,SHA1,6,30${LF}email,0,other,SHA1,6,30$LF"""
                    ),
            baseEntries() + ("yolks.csv" to "egg_id,nest_slot,secret,algorithm,digits,period\nemail,0,,SHA1,6,30\n"),
            baseEntries() + ("yolks.csv" to "egg_id,nest_slot,secret,algorithm,digits,period\nemail,0,NOT-BASE32,SHA1,6,30\n"),
        ).forEach { entries ->
            writeArchive(entries.entries.map { it.toPair() })

            expectThat(exchange.receive(password).failure).isTrue()
        }
    }

    // @verifies REQ-0029
    @Test
    fun rejectsDuplicateEntriesAndUnterminatedCsvFields() {
        writeArchive(baseEntries().entries.map { it.toPair() } + ("nests.csv" to "nest_slot,nest_name\n0,home\n"))

        expectThat(exchange.receive(password).failure).isTrue()

        writeArchive(
            baseEntries().entries.map { it.toPair() }.map { (name, content) ->
                if (name == "nests.csv") name to """nest_slot,nest_name$LF"0","home""" else name to content
            },
        )

        expectThat(exchange.receive(password).failure).isTrue()
    }

    // @verifies REQ-0027
    @Test
    fun scrubsCompletedFieldsWhenCsvParsingAborts() {
        writeArchive(listOf("eggs.csv" to """egg_id,nest_slot,password${LF}email,0,first${LF}bank,0,"unfinished"""))
        val parsedFields = mutableListOf<Shell>()
        mockkObject(Shell.Companion)
        try {
            every { shellOf(any<ByteArray>()) } answers { callOriginal().also(parsedFields::add) }

            expectThat(exchange.receive(password).failure).isTrue()
        } finally {
            unmockkObject(Shell.Companion)
        }

        val originalFields = listOf("egg_id", "nest_slot", "password", "email", "0", "first", "bank", "0")
        expectThat(parsedFields.map(Shell::size)) isEqualTo originalFields.map(String::length)
        parsedFields.zip(originalFields).forEach { (field, original) ->
            expectThat(original.indices.all { field.getChar(it) != original[it] }).isTrue()
        }
    }

    @Test
    fun importsQuotedCsvFieldsWithEscapedQuotesAndCarriageReturns() {
        writeArchive(
            baseEntries().entries.map { (name, content) ->
                if (name == "eggs.csv") {
                    name to """egg_id,nest_slot,password${CR}${LF}email,0,"password ""quoted""${QUOTE}${CR}$LF"""
                } else {
                    name to content
                }
            },
        )

        expectThat(exchange.receive(password).getOrNull()) isEqualTo mapOf(
            createNest(shellOf("home"), Slot.DEFAULT) to listOf(
                PasswordInfo(
                    ShellPair(shellOf("email"), shellOf("password \"quoted\"")),
                    List(Slot.entries.size) { ShellPair(emptyShell(), emptyShell()) },
                ),
            ),
        )
    }

    private fun baseEntries() = linkedMapOf(
        "manifest.txt" to
            """format=passbird-export${LF}version=1${LF}encryption=zip-aes-256${LF}files=nests.csv,eggs.csv,proteins.csv,yolks.csv$LF""",
        "nests.csv" to """nest_slot,nest_name${LF}0,home$LF""",
        "eggs.csv" to """egg_id,nest_slot,password${LF}email,0,password$LF""",
        "proteins.csv" to """egg_id,nest_slot,slot,type,structure$LF""",
        "yolks.csv" to """egg_id,nest_slot,secret,algorithm,digits,period$LF""",
    )

    private fun yolk(secret: String, algorithm: String, digits: Int, period: Int): PasswordYolkInfo {
        val parsed = YolkInputParser().parse(shellOf(secret))
        return PasswordYolkInfo(secret = parsed.secret, algorithm = algorithm, digits = digits, periodSeconds = period)
    }

    private fun emptyProteins() = List(Slot.entries.size) { ShellPair(emptyShell(), emptyShell()) }

    private fun decryptedEntries() = ZipFile(exchangeFile.toFile(), password).use { zip ->
        zip.fileHeaders.associate { header ->
            header.fileName to zip.getInputStream(header).use { it.readBytes().toString(UTF_8) }
        }
    }

    private fun writeArchive(entries: List<Pair<String, String>>, configure: ZipParameters.() -> Unit = {}) {
        ZipOutputStream(
            Files.newOutputStream(exchangeFile, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING),
            password,
        ).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(
                    ZipParameters().apply {
                        fileNameInZip = name
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        configure()
                    },
                )
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }
}

private const val CR = "\r"

private const val LF = "\n"
private const val QUOTE = "\""
