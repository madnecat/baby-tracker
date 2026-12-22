package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import fr.candelaresi.serelina.legacy.testing.LegacyFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Chaque ligne des tableaux de correspondance de `migration-0.20.md`, relue dans PostgreSQL après un vrai import. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImportMappingTest {
    @TempDir
    lateinit var folder: Path
    private lateinit var home: AliceAndBob
    private lateinit var household: UUID

    @BeforeTest
    fun importOnce() {
        if (::household.isInitialized) return
        home = AliceAndBob(folder)
        val run = run(ImportMode.IMPORT, home.file, home.mapping)
        assertEquals(ImportCommand.OK, run.code, run.output)
        household = query("SELECT household_id FROM memberships m JOIN accounts a ON a.id = m.account_id WHERE a.email = ?", home.aliceEmail) {
            getObject(1, UUID::class.java)
        }.single()
        assertTrue(run.output.contains(household.toString()))
    }

    private fun account(email: String) = query("SELECT id FROM accounts WHERE email = ?", email) { getObject(1, UUID::class.java) }.single()

    private fun person(name: String) =
        query("SELECT id FROM persons WHERE household_id = ? AND display_name = ?", household, name) { getObject(1, UUID::class.java) }.single()

    private fun features(name: String) = query(
        "SELECT feature FROM person_features WHERE household_id = ? AND person_id = ? AND enabled", household, person(name),
    ) { getString(1) }.toSet()

    private class Row(val person: UUID, val end: Instant, val details: JsonElement, val by: UUID?, val created: Instant, val updated: Instant)

    private fun event(start: String): Row = query(
        "SELECT person_id, ended_at, details, entered_by, created_at, updated_at FROM events WHERE household_id = ? AND started_at = ?::timestamptz", household, start,
    ) {
        Row(
            getObject(1, UUID::class.java), getTimestamp(2).toInstant(), Json.parseToJsonElement(getString(3)),
            getObject(4, UUID::class.java), getTimestamp(5).toInstant(), getTimestamp(6).toInstant(),
        )
    }.single()

    private fun assertDetails(expected: String, start: String) = assertEquals(Json.parseToJsonElement(expected), event(start).details, start)

    @Test
    fun `les comptes sont complets, avec leur mot de passe`() {
        val rows = query(
            "SELECT display_name, language, theme, units, password_hash, email_verified_at, health_consent_at, created_at, blocked_at FROM accounts WHERE email IN (?, ?) ORDER BY display_name",
            home.aliceEmail, home.bobEmail,
        ) { (1..9).map { getString(it) } to getTimestamp(6).toInstant() }
        assertEquals(listOf("Alice", "fr", "dark", "metric", LegacyFile.FAKE_BCRYPT), rows[0].first.take(5))
        assertEquals(listOf("Bob", "en", null, "metric", LegacyFile.FAKE_BCRYPT), rows[1].first.take(5))
        rows.forEach { (columns, verifiedAt) ->
            assertEquals(AliceAndBob.NOW, verifiedAt)
            assertEquals(columns[5], columns[6], "consentement santé")
            assertNull(columns[8])
        }
        val created = query("SELECT created_at FROM accounts WHERE email = ?", home.bobEmail) { getTimestamp(1).toInstant() }.single()
        assertEquals(Instant.parse("2026-08-01T09:00:00Z"), created)
    }

    @Test
    fun `le foyer, ses deux parents et leurs fiches`() {
        val settings = query("SELECT timezone, night_start::text, night_end::text, freezer_enabled FROM households WHERE id = ?", household) {
            listOf(getString(1), getString(2), getString(3), getBoolean(4))
        }.single()
        assertEquals(listOf<Any>("Europe/London", "19:00:00", "07:00:00", true), settings)
        val members = query("SELECT account_id, role, person_id FROM memberships WHERE household_id = ?", household) {
            Triple(getObject(1, UUID::class.java), getString(2), getObject(3, UUID::class.java))
        }.toSet()
        assertEquals(setOf(Triple(account(home.aliceEmail), "parent", person("Alice")), Triple(account(home.bobEmail), "parent", person("Bob"))), members)
        assertEquals(setOf("contractions", "medication_temperature"), features("Alice"))
        assertEquals(setOf("medication_temperature"), features("Bob"))
    }

    @Test
    fun `l'enfant, ses essentiels et les fonctions dont il a des donnees`() {
        val child = query("SELECT kind, sex, birth_date::text, due_date, growth_reference FROM persons WHERE id = ?", person("Zoé")) { (1..5).map { getString(it) } }.single()
        assertEquals(listOf("child", "female", "2026-08-02", null, null), child)
        assertEquals(setOf("breastfeeding", "bottle", "diapers", "sleep", "medication_temperature", "outings", "growth"), features("Zoé"))
    }

    @Test
    fun `les saisies gardent leur auteur et leurs dates`() {
        assertEquals(AliceAndBob.EVENTS, query("SELECT count(*) FROM events WHERE household_id = ?", household) { getInt(1) }.single())
        val bottle = event("2026-12-19T22:00:00Z")
        assertEquals(account(home.bobEmail), bottle.by)
        assertEquals(person("Zoé"), bottle.person)
        assertEquals(Instant.parse("2026-12-19T22:00:00Z"), bottle.end)
        assertEquals(Instant.parse("2026-09-20T00:00:00Z"), bottle.created)
        assertEquals(Instant.parse("2026-09-21T00:00:00Z"), bottle.updated)
        assertEquals(Instant.parse("2026-12-20T03:30:00Z"), event("2026-12-19T23:00:00Z").end)
    }

    @Test
    fun `les tetees - un cote, les deux, des pauses`() {
        assertDetails("""{"firstSide":"left","sides":{"left":1080,"right":0},"quality":"hard_latch","afterFeed":"satisfied"}""", "2026-12-20T06:00:00Z")
        // Les deux côtés : la répartition reste vide, on n'invente pas.
        assertDetails("""{"firstSide":"right","pauses":[{"from":"2026-12-20T09:40:00Z","to":"2026-12-20T09:42:00Z"}]}""", "2026-12-20T09:30:00Z")
        // 20 minutes, moins 2 de pause, moins les 3 dernières (pause restée ouverte).
        assertDetails(
            """{"firstSide":"right","sides":{"left":0,"right":900},"pauses":[{"from":"2026-12-19T09:05:00Z","to":"2026-12-19T09:07:00Z"},{"from":"2026-12-19T09:17:00Z","to":"2026-12-19T09:20:00Z"}]}""",
            "2026-12-19T09:00:00Z",
        )
    }

    @Test
    fun `biberons, couches, sortie, temperature de l'enfant`() {
        assertDetails("""{"volumeMl":120,"contents":"formula"}""", "2026-12-20T07:15:00Z")
        assertDetails("""{"wet":true,"dirty":true,"consistency":"soft"}""", "2026-12-20T08:05:00Z")
        assertDetails("""{"wet":true,"dirty":false}""", "2026-12-20T10:00:00Z")
        assertDetails("""{"location":"Parc"}""", "2026-12-18T14:00:00Z")
        assertDetails("""{"tenthsC":378}""", "2026-12-18T18:00:00Z")
        assertEquals(person("Zoé"), event("2026-12-18T18:00:00Z").person)
    }

    @Test
    fun `l'onglet Maman va sur la fiche d'Alice`() {
        assertDetails("""{"intensity":"strong"}""", "2026-08-01T20:00:00Z")
        assertDetails("{}", "2026-08-01T20:10:00Z")
        assertDetails("""{"tenthsC":383}""", "2026-08-10T18:00:00Z")
        val starts = listOf("2026-08-01T20:00:00Z", "2026-08-01T20:10:00Z", "2026-08-10T18:00:00Z", "2026-12-19T08:00:00Z", "2026-12-20T08:00:00Z", "2026-09-19T21:30:00Z")
        starts.forEach { assertEquals(person("Alice"), event(it).person, it) }
        assertEquals(starts.size, query("SELECT count(*) FROM events WHERE person_id = ?", person("Alice")) { getInt(1) }.single())
    }

    @Test
    fun `une fiche de medicament par personne et par nom, avec les valeurs de la derniere prise`() {
        val sheets = query(
            "SELECT p.display_name, m.name, m.preset_key, m.dose_amount::float8, m.dose_unit, m.interval_minutes, m.max_doses_per_24h, m.daily, m.archived_at IS NOT NULL " +
                "FROM medications m JOIN persons p ON p.id = m.person_id WHERE m.household_id = ? ORDER BY 1, 2",
            household,
        ) { (1..9).map { getObject(it) } }
        // Un nom suggéré prend l'écriture de la liste de la v1.0.
        assertEquals(
            listOf(
                listOf("Alice", "Gaviscon (sachet)", null, null, null, null, null, false, true),
                listOf("Alice", "Paracetamol", "paracetamol", 0.5, "g", 240, null, false, false),
                listOf("Zoé", "Paracetamol", "paracetamol", 2.5, "ml", 360, null, false, false),
                listOf("Zoé", "Vitamin D", "vitamin_d", 3.0, "drops", 1440, null, false, false),
            ),
            sheets,
        )
        // Chaque prise garde sa propre dose, et vise la fiche de son nom.
        assertDetails("""{"doseAmount":1,"doseUnit":"g"}""", "2026-12-19T08:00:00Z")
        assertDetails("""{"doseAmount":0.5,"doseUnit":"g"}""", "2026-12-20T08:00:00Z")
        assertDetails("{}", "2026-09-19T21:30:00Z")
        val linked = query("SELECT count(*) FROM events WHERE household_id = ? AND medication_id IS NOT NULL", household) { getInt(1) }.single()
        assertEquals(5, linked)
    }

    @Test
    fun `les mesures de croissance, en grammes et en millimetres`() {
        val rows = query(
            "SELECT measured_on::text, weight_g, length_mm, head_circumference_mm, notes, entered_by FROM growth_measurements WHERE household_id = ? ORDER BY 1", household,
        ) { (1..6).map { getObject(it) } }
        assertEquals(
            listOf(
                listOf("2026-08-02", 3450, 505, 342, "Naissance", account(home.aliceEmail)),
                listOf("2026-09-15", 4350, null, null, null, account(home.bobEmail)),
            ),
            rows,
        )
    }

    @Test
    fun `les poches de lait, avec leur statut`() {
        val rows = query(
            "SELECT reference, quantity_ml, frozen_on::text, expires_on::text, status, status_at IS NOT NULL, notes, entered_by, status_by FROM freezer_bags WHERE household_id = ? ORDER BY 1",
            household,
        ) { (1..9).map { getObject(it) } }
        assertEquals(
            listOf(
                listOf(1, 120, "2026-09-01", "2027-03-01", "used", true, null, account(home.aliceEmail), null),
                listOf(2, 120, "2026-09-01", "2027-03-01", "expired", false, null, null, null),
                listOf(3, 120, "2026-09-01", "2027-03-01", "frozen", false, "Fond du tiroir", account(home.bobEmail), null),
                listOf(4, 120, "2026-09-01", "2026-10-01", "frozen", false, null, account(home.aliceEmail), null),
            ),
            rows,
        )
    }
}
