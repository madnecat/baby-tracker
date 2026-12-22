package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import fr.candelaresi.serelina.legacy.testing.LegacyFile
import fr.candelaresi.serelina.persistence.household.listPersons
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Tout ou rien, jamais deux fois, un foyer à part, et rien de privé à l'écran (B-117, migration-0.20.md). */
class ImportSafetyTest {
    @TempDir
    lateinit var folder: Path

    private fun assertNothingPrivate(home: AliceAndBob, run: CommandRun) = home.privateValues.forEach {
        assertFalse(run.output.contains(it, ignoreCase = true), "une donnée fictive est sortie : $it\n${run.output}")
    }

    @Test
    fun `l'essai et la repetition comptent tout et n'ecrivent rien`() {
        val home = AliceAndBob(folder)
        val before = rowCounts()
        listOf(ImportMode.TRIAL to home.mapping, ImportMode.REHEARSAL to "").forEach { (mode, mapping) ->
            val run = runImport(mode, home.file, mapping)
            assertEquals(ImportCommand.OK, run.code, run.output)
            assertTrue(run.output.contains("Saisies : ${AliceAndBob.EVENTS}, dont ${AliceAndBob.MOM_EVENTS} pour"), run.output)
            assertTrue(run.output.contains("médicament créées : ${AliceAndBob.MEDICATIONS}, dont 1 retirées"), run.output)
            assertTrue(run.output.contains("poches de lait : 5") && run.output.contains("rien n'a été gardé"), run.output)
            listOf("Fuseau du foyer : Europe/London", "2 notes de", "1 tétées à plusieurs").forEach { assertTrue(run.output.contains(it), run.output) }
            assertNothingPrivate(home, run)
        }
        assertEquals(before, rowCounts())
    }

    @Test
    fun `une relance apres un succes est refusee`() {
        val home = AliceAndBob(folder)
        val first = runImport(ImportMode.IMPORT, home.file, home.mapping)
        assertEquals(ImportCommand.OK, first.code, first.output)
        assertNothingPrivate(home, first)
        val before = rowCounts()
        val sameInCapitals = "${home.aliceUsername} ${home.aliceEmail.uppercase()}\n${home.bobUsername} ${home.bobEmail.uppercase()}\n"
        val second = runImport(ImportMode.IMPORT, home.file, sameInCapitals)
        assertEquals(ImportCommand.REFUSED, second.code)
        assertTrue(second.output.contains("users, ligne 1 : l'adresse de ce parent a déjà un compte"), second.output)
        assertNothingPrivate(home, second)
        assertEquals(before, rowCounts())
    }

    @Test
    fun `une erreur SQL au milieu n'ecrit rien et ne montre aucune valeur`() {
        val home = AliceAndBob(folder)
        // Une poche trop grande, écrite en dernier : PostgreSQL la refuse quand tout le reste est déjà écrit.
        home.file.exec("UPDATE freezer_bags SET quantity_ml = 900, notes = 'Alice' WHERE id = 3")
        val before = rowCounts()
        val run = runImport(ImportMode.IMPORT, home.file, home.mapping)
        assertEquals(ImportCommand.FAILED, run.code)
        assertTrue(run.output.contains("SQL 23514"), run.output)
        assertNothingPrivate(home, run)
        assertEquals(before, rowCounts())
    }

    @Test
    fun `deux foyers importes restent isoles`() {
        val homes = List(2) { AliceAndBob(folder) }
        homes.forEach { assertEquals(ImportCommand.OK, runImport(ImportMode.IMPORT, it.file, it.mapping).code) }
        val (first, second) = homes.map { HouseholdId(householdOf(it.aliceEmail)) }
        assertNotEquals(first, second)
        DATABASE.inHousehold(first) {
            assertEquals(3, listPersons(first, childrenOnly = false).size)
            assertEquals(0, listPersons(second, childrenOnly = false).size)
        }
    }

    @Test
    fun `une ligne refusee arrete tout, avec toutes les raisons en une fois`() {
        val home = AliceAndBob(folder)
        val running = home.file.event("sleep", "2026-12-20T12:00:00.000Z", end = null)
        val badDate = home.file.event("diaper", "20/12/2026 Alice", details = """{"wet":true}""")
        val badTemperature = home.file.event("temperature", "2026-12-20T12:30:00.000Z", details = """{"valueC":52}""")
        val badJson = home.file.event("bottle", "2026-12-20T12:40:00.000Z", details = """{"volumeMl":"Alice"}""")
        val emptyGrowth = home.file.growth("2026-10-01")
        val before = rowCounts()
        val run = runImport(ImportMode.IMPORT, home.file, home.mapping)
        assertEquals(ImportCommand.REFUSED, run.code)
        listOf("events, ligne $running : minuteur", "events, ligne $badDate : started_at", "events, ligne $badTemperature : ", "events, ligne $badJson : details.volumeMl", "growth_measurements, ligne $emptyGrowth : ")
            .forEach { assertTrue(run.output.contains(it), "$it\n${run.output}") }
        assertTrue(run.output.contains("À corriger (5)"), run.output)
        assertNothingPrivate(home, run)
        assertEquals(before, rowCounts())
    }

    @Test
    fun `un fichier d'une autre version, ou qui n'est pas une base, est refuse`() {
        val old = runImport(ImportMode.TRIAL, LegacyFile.create(folder, version = 7), "alice alice@example.test")
        assertEquals(ImportCommand.REFUSED, old.code)
        assertTrue(old.output.contains("trouvé : 7"), old.output)
        val home = AliceAndBob(folder)
        Files.writeString(home.file.path, "Alice, Bob et Zoé".repeat(100))
        val broken = runImport(ImportMode.TRIAL, home.file, home.mapping)
        assertEquals(ImportCommand.REFUSED, broken.code)
        assertNothingPrivate(home, broken)
    }

    @Test
    fun `des adresses mal collees sont refusees avant toute ecriture`() {
        val home = AliceAndBob(folder)
        val run = runImport(ImportMode.IMPORT, home.file, home.mapping + "carol pas-une-adresse")
        assertEquals(ImportCommand.INVALID_INPUT, run.code)
        assertTrue(run.output.contains("ligne 3"), run.output)
        assertNothingPrivate(home, run)
    }
}
