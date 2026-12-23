package fr.candelaresi.serelina.persistence.testing

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.persistence.DatabaseSettings
import java.sql.Connection
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random

/**
 * Les builders de données fictives (docs/v1/tests.md, « Données de test »).
 *
 * Chacun a des valeurs par défaut : un test ne précise que ce qui compte pour lui.
 * Prénoms d'une liste fixe, adresses en `@example.test`, dates fixes, hasard à graine fixe.
 * Tout passe par le compte applicatif et le foyer déclaré, comme l'app : un builder ne peut donc
 * pas créer ce que l'app ne pourrait pas créer.
 *
 * Exemple :
 * ```
 * TestData().use { data ->
 *     val foyer = data.unFoyer()
 *     val lea = data.unEnfant(foyer, naissance = LocalDate.parse("2026-01-10"))
 *     data.uneTetee(foyer, lea, debut = Instant.parse("2026-03-01T03:00:00Z"))
 * }
 * ```
 */
class TestData(settings: DatabaseSettings = TestPostgres.appSettings, seed: Int = 42) : AutoCloseable {
    private val conn: Connection = TestPostgres.connect(settings).apply { autoCommit = false }
    private val random = Random(seed)

    /** Un foyer créé par [unFoyer] : son identifiant, son premier parent (compte et fiche adulte). */
    data class Foyer(val id: HouseholdId, val parent: AccountId, val parentPerson: PersonId)

    /** Un compte confirmé, avec son consentement santé. */
    fun unCompte(
        prenom: String = PRENOMS.random(random),
        email: String = "${prenom.lowercase()}.${UUID.randomUUID().toString().take(8)}@example.test",
        langue: String = "fr",
        /** Un vrai hachage pour se connecter dans un test (B-103) ; par défaut, aucun mot de passe ne marche. */
        motDePasseHachage: String = "\$argon2id\$fictif",
    ): AccountId = central {
        val id = AccountId.random()
        conn.prepareStatement(
            """INSERT INTO accounts (id, email, email_verified_at, password_hash, display_name, language, health_consent_at)
               VALUES (?, ?, ?, ?, ?, ?, ?)""",
        ).use {
            it.setObject(1, id.value)
            it.setString(2, email)
            it.setTimestamp(3, Timestamp.from(DATE_FIXE))
            it.setString(4, motDePasseHachage)
            it.setString(5, prenom)
            it.setString(6, langue)
            it.setTimestamp(7, Timestamp.from(DATE_FIXE))
            it.executeUpdate()
        }
        id
    }

    /** Un foyer, avec un parent (compte, fiche adulte, adhésion). */
    fun unFoyer(
        fuseau: String = "Europe/London",
        parent: AccountId = unCompte(),
        /** Celles de sa fiche. Un vrai parent a [FONCTIONS_PARENT] dès l'inscription ; ici, aucune par défaut. */
        fonctions: List<String> = emptyList(),
    ): Foyer {
        val id = HouseholdId.random()
        val personne = PersonId.random()
        inHousehold(id) {
            conn.prepareStatement("INSERT INTO households (id, timezone) VALUES (?, ?)").use {
                it.setObject(1, id.value); it.setString(2, fuseau); it.executeUpdate()
            }
            insertPerson(id, personne, kind = "adult", nom = prenomDe(parent))
            insertFeatures(id, personne, fonctions)
            conn.prepareStatement("INSERT INTO memberships (household_id, account_id, role, person_id) VALUES (?, ?, 'parent', ?)").use {
                it.setObject(1, id.value); it.setObject(2, parent.value); it.setObject(3, personne.value); it.executeUpdate()
            }
        }
        return Foyer(id, parent, personne)
    }

    /** Un autre membre du foyer : un second parent (avec sa fiche) ou un aidant (sans fiche). */
    fun unMembre(
        foyer: Foyer,
        role: String = "caregiver",
        compte: AccountId = unCompte(),
        /** Celles de sa fiche, comme dans [unFoyer] ; sans effet pour un aidant, qui n'a pas de fiche. */
        fonctions: List<String> = emptyList(),
    ): AccountId {
        inHousehold(foyer.id) {
            val personne = if (role == "parent") PersonId.random() else null
            if (personne != null) {
                insertPerson(foyer.id, personne, "adult", prenomDe(compte))
                insertFeatures(foyer.id, personne, fonctions)
            }
            conn.prepareStatement("INSERT INTO memberships (household_id, account_id, role, person_id) VALUES (?, ?, ?, ?)").use {
                it.setObject(1, foyer.id.value); it.setObject(2, compte.value); it.setString(3, role); it.setObject(4, personne?.value); it.executeUpdate()
            }
        }
        return compte
    }

    /** Un enfant. `naissance = null` : « À venir ». */
    fun unEnfant(
        foyer: Foyer,
        prenom: String = PRENOMS.random(random),
        naissance: LocalDate? = LocalDate.parse("2026-01-10"),
        /** La date prévue d'un enfant « À venir » (B-106 : un enfant a toujours une date). */
        prevue: LocalDate? = if (naissance == null) LocalDate.parse("2026-03-01") else null,
        sexe: String = "female",
        fonctions: List<String> = FONCTIONS_ENFANT,
    ): PersonId {
        val id = PersonId.random()
        inHousehold(foyer.id) {
            insertPerson(foyer.id, id, "child", prenom, sexe = sexe, naissance = naissance, prevue = prevue)
            insertFeatures(foyer.id, id, fonctions)
        }
        return id
    }

    /** Une saisie. `fin = null` : un minuteur en cours. [details] est du JSON. */
    fun uneSaisie(
        foyer: Foyer,
        personne: PersonId,
        type: String,
        debut: Instant = DATE_FIXE,
        fin: Instant? = debut,
        details: String = "{}",
        medicament: UUID? = null,
        id: UUID = UUID.randomUUID(),
        saisiePar: AccountId? = foyer.parent,
    ): UUID {
        inHousehold(foyer.id) {
            conn.prepareStatement(
                """INSERT INTO events (household_id, id, person_id, type, started_at, ended_at, medication_id, details, entered_by)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)""",
            ).use {
                it.setObject(1, foyer.id.value); it.setObject(2, id); it.setObject(3, personne.value); it.setString(4, type)
                it.setTimestamp(5, Timestamp.from(debut)); it.setTimestamp(6, fin?.let(Timestamp::from))
                it.setObject(7, medicament); it.setString(8, details); it.setObject(9, saisiePar?.value)
                it.executeUpdate()
            }
        }
        return id
    }

    fun uneTetee(foyer: Foyer, enfant: PersonId, debut: Instant = DATE_FIXE, fin: Instant? = debut.plusSeconds(15 * 60), premierCote: String = "left") =
        uneSaisie(foyer, enfant, "breastfeeding", debut, fin, """{"firstSide": "$premierCote"}""")

    fun unBiberon(foyer: Foyer, enfant: PersonId, debut: Instant = DATE_FIXE, volumeMl: Int = 120) =
        uneSaisie(foyer, enfant, "bottle", debut, debut, """{"volumeMl": $volumeMl, "contents": "formula"}""")

    fun uneCouche(foyer: Foyer, enfant: PersonId, debut: Instant = DATE_FIXE, mouillee: Boolean = true, sale: Boolean = false) =
        uneSaisie(foyer, enfant, "diaper", debut, debut, """{"wet": $mouillee, "dirty": $sale}""")

    fun unSommeil(foyer: Foyer, enfant: PersonId, debut: Instant = DATE_FIXE, fin: Instant? = debut.plusSeconds(90 * 60)) =
        uneSaisie(foyer, enfant, "sleep", debut, fin)

    /** Une fiche de médicament. `intervalleMinutes = null` et `quotidien = false` : « à la demande ». */
    fun unMedicament(
        foyer: Foyer,
        personne: PersonId,
        nom: String = "Paracétamol",
        intervalleMinutes: Int? = 6 * 60,
        max24h: Int? = 4,
        quotidien: Boolean = false,
    ): UUID {
        val id = UUID.randomUUID()
        inHousehold(foyer.id) {
            conn.prepareStatement(
                """INSERT INTO medications (household_id, id, person_id, name, dose_amount, dose_unit, interval_minutes, max_doses_per_24h, daily)
                   VALUES (?, ?, ?, ?, 2.5, 'ml', ?, ?, ?)""",
            ).use {
                it.setObject(1, foyer.id.value); it.setObject(2, id); it.setObject(3, personne.value); it.setString(4, nom)
                it.setObject(5, intervalleMinutes); it.setObject(6, max24h); it.setBoolean(7, quotidien)
                it.executeUpdate()
            }
        }
        return id
    }

    fun unePrise(foyer: Foyer, personne: PersonId, medicament: UUID, debut: Instant = DATE_FIXE) =
        uneSaisie(foyer, personne, "medication", debut, debut, """{"doseAmount": 2.5, "doseUnit": "ml"}""", medicament = medicament)

    /** Une poche du congélateur. */
    fun unePoche(
        foyer: Foyer,
        numero: Int,
        quantiteMl: Int = 120,
        congeleeLe: LocalDate = LocalDate.parse("2026-02-01"),
        statut: String = "frozen",
    ): UUID {
        val id = UUID.randomUUID()
        inHousehold(foyer.id) {
            conn.prepareStatement(
                """INSERT INTO freezer_bags (household_id, id, reference, quantity_ml, frozen_on, expires_on, status, entered_by)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
            ).use {
                it.setObject(1, foyer.id.value); it.setObject(2, id); it.setInt(3, numero); it.setInt(4, quantiteMl)
                it.setObject(5, congeleeLe); it.setObject(6, congeleeLe.plusMonths(4)); it.setString(7, statut); it.setObject(8, foyer.parent.value)
                it.executeUpdate()
            }
        }
        return id
    }

    /** Une mesure de croissance. */
    fun uneMesure(foyer: Foyer, enfant: PersonId, le: LocalDate = LocalDate.parse("2026-02-10"), poidsG: Int? = 4200, tailleMm: Int? = 540): UUID {
        val id = UUID.randomUUID()
        inHousehold(foyer.id) {
            conn.prepareStatement(
                "INSERT INTO growth_measurements (household_id, id, person_id, measured_on, weight_g, length_mm) VALUES (?, ?, ?, ?, ?, ?)",
            ).use {
                it.setObject(1, foyer.id.value); it.setObject(2, id); it.setObject(3, enfant.value); it.setObject(4, le)
                it.setObject(5, poidsG); it.setObject(6, tailleMm)
                it.executeUpdate()
            }
        }
        return id
    }

    /** Exécute [block] dans une transaction qui déclare le foyer, comme `Database.inHousehold`. */
    fun <T> inHousehold(householdId: HouseholdId, block: (Connection) -> T): T = inTransaction {
        conn.prepareStatement("SELECT set_config('serelina.household_id', ?, true)").use {
            it.setString(1, householdId.value.toString()); it.executeQuery().close()
        }
        block(conn)
    }

    /** Exécute [block] dans une transaction sans foyer déclaré (tables du niveau central). */
    fun <T> central(block: (Connection) -> T): T = inTransaction(block)

    private fun <T> inTransaction(block: (Connection) -> T): T = try {
        block(conn).also { conn.commit() }
    } catch (e: Exception) {
        conn.rollback()
        throw e
    }

    private fun insertPerson(household: HouseholdId, id: PersonId, kind: String, nom: String, sexe: String? = null, naissance: LocalDate? = null, prevue: LocalDate? = null) {
        conn.prepareStatement("INSERT INTO persons (household_id, id, kind, display_name, sex, birth_date, due_date) VALUES (?, ?, ?, ?, ?, ?, ?)").use {
            it.setObject(1, household.value); it.setObject(2, id.value); it.setString(3, kind); it.setString(4, nom)
            it.setString(5, sexe); it.setObject(6, naissance); it.setObject(7, prevue)
            it.executeUpdate()
        }
    }

    private fun insertFeatures(household: HouseholdId, person: PersonId, features: List<String>) {
        conn.prepareStatement("INSERT INTO person_features (household_id, person_id, feature, enabled) VALUES (?, ?, ?, true)").use {
            for (f in features) {
                it.setObject(1, household.value); it.setObject(2, person.value); it.setString(3, f); it.addBatch()
            }
            it.executeBatch()
        }
    }

    private fun prenomDe(compte: AccountId): String =
        conn.prepareStatement("SELECT display_name FROM accounts WHERE id = ?").use {
            it.setObject(1, compte.value)
            it.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else "Parent" }
        }

    override fun close() = conn.close()

    companion object {
        /** Une date fixe et fictive : les tests ne dépendent jamais du jour où ils tournent. */
        val DATE_FIXE: Instant = Instant.parse("2026-03-01T09:00:00Z")

        /** Prénoms d'une liste fixe, visiblement fictifs dans un jeu de test. */
        val PRENOMS = listOf("Alix", "Basile", "Camille", "Dany", "Eden", "Flore", "Gaby", "Hugo", "Ilona", "Jules")

        val FONCTIONS_ENFANT = listOf("breastfeeding", "bottle", "diapers", "sleep", "night_and_naps", "growth", "medication_temperature")

        /** Les fonctions d'office d'un parent, comme à l'inscription (`Feature.ADULT_DEFAULTS`). */
        val FONCTIONS_PARENT = Feature.ADULT_DEFAULTS.map { it.code }
    }
}
