package fr.candelaresi.serelina.persistence.schema

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.time

// Les tables des foyers (migration V002, base-de-donnees.md « Données d'un foyer ») : toutes sous la règle
// par ligne (V003), donc lues et écrites dans une transaction qui a déclaré son foyer. Seules les colonnes
// que l'app lit ou écrit sont décrites ; chaque carte ajoute les siennes (B-106 enfants, B-107 saisies…).

object HouseholdsTable : Table("households") {
    val id = householdId("id")
    val timezone = text("timezone")
    val nightStart = time("night_start")
    val nightEnd = time("night_end")
    // `freezer_enabled` (V002) existe encore en base mais ne sert plus (B-119) : une prochaine version la supprime,
    // quand plus aucune copie de l'API ne la lit pendant un déploiement ni un retour arrière.
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(id)
}

object PersonsTable : Table("persons") {
    val householdId = householdId("household_id")
    val id = personId("id")
    val kind = text("kind")
    /** Vide seulement pour un enfant « à venir » sans prénom (migration V005, B-106). */
    val displayName = text("display_name").nullable()
    val sex = text("sex").nullable()
    val birthDate = date("birth_date").nullable()
    val dueDate = date("due_date").nullable()
    val growthReference = text("growth_reference").nullable()
    /** Le compte à qui est cette fiche adulte, même s'il a quitté le foyer : elle part avec lui (migration V007, B-113). */
    val accountId = accountId("account_id").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, id)
}

/** Les fonctions à la carte, par personne (B-106). Pas de ligne : la fonction n'a jamais été activée. */
object PersonFeaturesTable : Table("person_features") {
    val householdId = householdId("household_id")
    val personId = personId("person_id")
    val feature = text("feature")
    val enabled = bool("enabled")
    val changedAt = instant("changed_at")
    override val primaryKey = PrimaryKey(householdId, personId, feature)
}

object MembershipsTable : Table("memberships") {
    val householdId = householdId("household_id")
    val accountId = accountId("account_id")
    val role = role("role")
    val personId = personId("person_id").nullable()
    val joinedAt = instant("joined_at")
    override val primaryKey = PrimaryKey(householdId, accountId)
}

object InvitationsTable : Table("invitations") {
    val householdId = householdId("household_id")
    val id = invitationId("id")
    val tokenHash = text("token_hash")
    val role = role("role")
    val enteredBy = accountId("entered_by").nullable()
    val expiresAt = instant("expires_at")
    val usedAt = instant("used_at").nullable()
    val usedBy = accountId("used_by").nullable()
    val revokedAt = instant("revoked_at").nullable()
    val createdAt = instant("created_at")
    override val primaryKey = PrimaryKey(householdId, id)
}

/**
 * Les saisies (B-107). `details` est un objet JSON (`jsonb`), écrit seulement par les classes de `details` du
 * domaine. `ended_at` est vide pendant un minuteur.
 */
object EventsTable : Table("events") {
    val householdId = householdId("household_id")
    val id = eventId("id")
    val personId = personId("person_id")
    val type = text("type")
    val startedAt = instant("started_at")
    val endedAt = instant("ended_at").nullable()
    val medicationId = medicationId("medication_id").nullable()
    val details = jsonb("details")
    val enteredBy = accountId("entered_by").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, id)
}

/** Les fiches de médicaments (B-108 ; B-107 en lit la dose, copiée dans une prise). */
object MedicationsTable : Table("medications") {
    val householdId = householdId("household_id")
    val id = medicationId("id")
    val personId = personId("person_id")
    val name = text("name")
    val presetKey = text("preset_key").nullable()
    val doseAmount = decimal("dose_amount", 10, 3).nullable()
    val doseUnit = text("dose_unit").nullable()
    val intervalMinutes = integer("interval_minutes").nullable()
    val maxDosesPer24h = integer("max_doses_per_24h").nullable()
    val daily = bool("daily")
    /** Rempli au retrait (H2.17) : la fiche n'est plus listée, ses prises restent. */
    val archivedAt = instant("archived_at").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, id)
}

/** Les mesures de croissance (B-109) : grammes et millimètres. */
object GrowthMeasurementsTable : Table("growth_measurements") {
    val householdId = householdId("household_id")
    val id = growthMeasurementId("id")
    val personId = personId("person_id")
    val measuredOn = date("measured_on")
    val weightG = integer("weight_g").nullable()
    val lengthMm = integer("length_mm").nullable()
    val headCircumferenceMm = integer("head_circumference_mm").nullable()
    /** Texte libre, donnée de santé : jamais dans les logs. */
    val notes = text("notes").nullable()
    val enteredBy = accountId("entered_by").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, id)
}

/** Les poches du congélateur (B-110). « Périmée » se calcule à la lecture (`expires_on`) ; `expired` vient de la 0.20. */
object FreezerBagsTable : Table("freezer_bags") {
    val householdId = householdId("household_id")
    val id = freezerBagId("id")
    val reference = integer("reference")
    val quantityMl = integer("quantity_ml")
    val frozenOn = date("frozen_on")
    val expiresOn = date("expires_on")
    val status = text("status")
    val statusAt = instant("status_at").nullable()
    /** Qui l'a décongelée ou jetée (migration V006) : l'aidant n'annule que sa propre décongélation. */
    val statusBy = accountId("status_by").nullable()
    /** Texte libre, donnée de santé : jamais dans les logs. */
    val notes = text("notes").nullable()
    val enteredBy = accountId("entered_by").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, id)
}

/**
 * Ce que chaque compte affiche dans son foyer (B-112) : personne affichée, cartes d'Aujourd'hui (`{"mode", "order",
 * "hidden"}`), graphiques des Tendances (`{"charts": [...]}`, objet vide = ceux par défaut), suggestions écartées.
 */
object DisplayPreferencesTable : Table("display_preferences") {
    val householdId = householdId("household_id")
    val accountId = accountId("account_id")
    val displayedPersonId = personId("displayed_person_id").nullable()
    val todayCards = jsonb("today_cards")
    val trendsCards = jsonb("trends_cards")
    val dismissedSuggestions = jsonbArray("dismissed_suggestions")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, accountId)
}
