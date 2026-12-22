package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import fr.candelaresi.serelina.legacy.testing.LegacyFile
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Les parents, « Maman » et l'enfant : les cas qui arrêtent l'import, et ceux qui passent (sans PostgreSQL). */
class PeopleConversionTest {
    @TempDir
    lateinit var folder: Path

    /** Alice (1) et Bob (2), sans enfant ni saisie. */
    private fun file(mom: Long? = null, hideContractions: Boolean = false) = LegacyFile.create(folder).apply {
        user("alice", "Alice")
        user("bob", "Bob")
        settings(mom, hideContractions)
    }

    private fun LegacyFile.convert(mapping: String = BOTH) =
        convertHousehold(LegacyDatabase.read(path), ImportRequest(ParentMapping.parse(mapping), AliceAndBob.NOW))

    private fun LegacyFile.ready(mapping: String = BOTH): ConvertedHousehold = when (val result = convert(mapping)) {
        is ConversionResult.Ready -> result.household
        is ConversionResult.Refused -> fail("refusé : ${result.problems}")
    }

    private fun LegacyFile.problems(mapping: String = BOTH): List<String> = when (val result = convert(mapping)) {
        is ConversionResult.Ready -> emptyList()
        is ConversionResult.Refused -> result.problems.map { it.toString() }
    }

    private fun assertRefused(expected: String, problems: List<String>) {
        assertEquals(1, problems.size, problems.toString())
        assertTrue(problems.single().contains(expected), problems.toString())
    }

    private fun LegacyFile.contraction(by: Long = 1) = event("contraction", "2026-08-01T20:00:00.000Z", "2026-08-01T20:01:00.000Z", by = by)

    @Test
    fun `chaque parent a une adresse ou un tiret`() {
        assertRefused("users, ligne 2 : ce parent n'a ni adresse", file().problems("alice alice@example.test"))
        assertRefused("identifiant donné n'existe pas", file().problems("$BOTH\ncarol carol@example.test"))
        assertRefused("au moins un parent repris", file().problems("alice -\nbob -"))
    }

    @Test
    fun `les saisies d'un parent non repris restent, sans auteur`() {
        val home = file().apply {
            child()
            event("sleep", "2026-12-19T23:00:00.000Z", "2026-12-20T03:30:00.000Z", by = 2)
        }.ready("alice alice@example.test\nbob -")
        assertEquals(1, home.parents.size)
        assertNull(home.events.single().event.enteredBy)
    }

    @Test
    fun `des donnees Maman sans parent designe, ou non repris, arretent l'import`() {
        val unset = file(mom = null).apply { contraction() }
        assertRefused("sans parent désigné", unset.problems())
        assertRefused("cet identifiant n'existe pas", unset.problems("$BOTH\nmaman=carol"))
        assertEquals("Bob", unset.ready("$BOTH\nmaman=bob").mom?.account?.displayName)

        val left = file(mom = 1).apply { contraction() }
        assertRefused("users, ligne 1 : ce parent a les données", left.problems("alice -\nbob bob@example.test"))
        val moved = left.ready("alice -\nbob bob@example.test\nmaman=bob")
        assertEquals(moved.mom?.person, moved.events.single().event.personId)
        // Sans donnée « Maman », rien à demander.
        assertNull(file(mom = null).ready().mom)
    }

    @Test
    fun `la repetition prend le premier parent quand Maman n'est pas designee`() {
        val legacy = LegacyDatabase.read(file(mom = null).apply { contraction() }.path)
        val result = convertHousehold(legacy, ImportRequest(ParentMapping.rehearsal(legacy), AliceAndBob.NOW))
        assertEquals("Alice", assertIs<ConversionResult.Ready>(result).household.mom?.account?.displayName)
    }

    @Test
    fun `contractions masquees dans la 0_20 - gardees, mais la fonction est coupee`() {
        val home = file(mom = 1, hideContractions = true).apply { contraction() }.ready()
        assertEquals(false, home.contractionsEnabled)
        assertEquals(true, file(mom = 1).ready().contractionsEnabled)
        assertEquals(true, file(mom = 1).apply { child(birth = "2027-02-10") }.ready().contractionsEnabled)
        assertEquals(false, file(mom = 1).apply { child() }.ready().contractionsEnabled)
        assertEquals(1, home.events.size)
    }

    @Test
    fun `sans enfant - permis seulement sans saisie d'enfant`() {
        assertNull(file(mom = 1).apply { contraction() }.ready().child)
        assertRefused("pas d'enfant", file().apply { growth("2026-09-15", kg = 4.0) }.problems())
    }

    @Test
    fun `une naissance dans le futur est une date prevue`() {
        val child = checkNotNull(file().apply { child(birth = "2027-02-10") }.ready().child)
        assertEquals(LocalDate.parse("2027-02-10"), child.dueDate)
        assertNull(child.birthDate)
        val withRecords = file().apply {
            child(birth = "2027-02-10")
            event("diaper", "2026-12-20T08:00:00.000Z", details = """{"wet":true}""")
        }
        assertRefused("date de naissance dans le futur", withRecords.problems())
    }

    @Test
    fun `sans sortie ni mesure, l'enfant n'a que les essentiels`() {
        assertEquals(Feature.ESSENTIALS.toSet(), file().apply { child() }.ready().childFeatures.toSet())
    }

    private companion object {
        const val BOTH = "alice alice@example.test\nbob bob@example.test"
    }
}
