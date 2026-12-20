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
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(id)
}

object PersonsTable : Table("persons") {
    val householdId = householdId("household_id")
    val id = personId("id")
    val kind = text("kind")
    val displayName = text("display_name")
    val sex = text("sex").nullable()
    val birthDate = date("birth_date").nullable()
    val dueDate = date("due_date").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(householdId, id)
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

// Les tables qu'un foyer remplit, décrites ici seulement pour les compter (« le foyer est-il vide ? »,
// « combien de saisies ? »). Leurs autres colonnes viennent avec leurs cartes.

object EventsTable : Table("events") {
    val householdId = householdId("household_id")
    val enteredBy = accountId("entered_by").nullable()
}

object MedicationsTable : Table("medications") {
    val householdId = householdId("household_id")
}

object GrowthMeasurementsTable : Table("growth_measurements") {
    val householdId = householdId("household_id")
}

object FreezerBagsTable : Table("freezer_bags") {
    val householdId = householdId("household_id")
}
