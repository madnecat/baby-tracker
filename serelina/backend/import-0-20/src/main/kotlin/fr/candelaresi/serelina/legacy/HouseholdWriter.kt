package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.account.ProfileChanges
import fr.candelaresi.serelina.domain.account.ProfileResult
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.persistence.account.insertAccount
import fr.candelaresi.serelina.persistence.account.updateProfile
import fr.candelaresi.serelina.persistence.household.createHouseholdForParent
import fr.candelaresi.serelina.persistence.household.enableUnsetFeatures
import fr.candelaresi.serelina.persistence.household.insertChild
import fr.candelaresi.serelina.persistence.household.insertMembership
import fr.candelaresi.serelina.persistence.household.setFeature
import fr.candelaresi.serelina.persistence.household.setFreezerEnabled
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.FreezerBagsTable
import fr.candelaresi.serelina.persistence.schema.GrowthMeasurementsTable
import fr.candelaresi.serelina.persistence.schema.MedicationsTable
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import java.time.Instant

// Écrit un foyer converti, dans la transaction de l'appelant. Comptes, foyer, membres, enfant et fonctions passent
// par les dépôts de l'app (un foyer repris naît comme un foyer inscrit). Les listes s'écrivent ici par lots, avec leurs
// dates d'origine : les dépôts de l'app, eux, écrivent une ligne à la fois et la datent de maintenant.

/** Crée les comptes et le foyer, déclaré pour le reste de la transaction (règle par ligne). Rend son identifiant. */
internal fun JdbcTransaction.writeHousehold(converted: ConvertedHousehold, now: Instant): HouseholdId {
    converted.parents.forEach { insertParentAccount(it, now) }
    val first = converted.parents.first()
    val household = createHouseholdForParent(first.account.id, first.account.displayName, converted.timezone, first.createdAt, first.person)
    converted.parents.drop(1).forEach { insertMembership(household, it.account.id, Role.PARENT, it.account.displayName, it.createdAt, it.person) }
    converted.mom?.let { setFeature(household, it.person, Feature.CONTRACTIONS, converted.contractionsEnabled, now) }
    converted.child?.let {
        insertChild(household, it, now)
        enableUnsetFeatures(household, it.id, converted.childFeatures, now)
    }
    insertMedications(household, converted.medications, now)
    insertEvents(household, converted.events)
    insertGrowth(household, converted.growth)
    insertBags(household, converted.bags)
    if (converted.bags.isNotEmpty()) setFreezerEnabled(household, enabled = true, now)
    return household
}

private fun JdbcTransaction.insertParentAccount(parent: ConvertedParent, now: Instant) {
    val account = parent.account
    insertAccount(account, parent.createdAt)
    // `insertAccount` laisse le thème automatique et les unités métriques (la valeur de la base) : le thème s'écrit ensuite.
    account.theme?.let { theme ->
        val changes = ProfileChanges.check(displayName = null, language = null, units = null, theme = theme)
        updateProfile(account.id, (changes as ProfileResult.Valid).changes, now)
    }
}

private fun JdbcTransaction.insertMedications(household: HouseholdId, medications: List<ConvertedMedication>, now: Instant) {
    MedicationsTable.batchInsert(medications, shouldReturnGeneratedValues = false) {
        val medication = it.medication
        this[MedicationsTable.householdId] = household
        this[MedicationsTable.id] = medication.id
        this[MedicationsTable.personId] = medication.personId
        this[MedicationsTable.name] = medication.name
        this[MedicationsTable.presetKey] = medication.presetKey
        this[MedicationsTable.doseAmount] = medication.doseAmount
        this[MedicationsTable.doseUnit] = medication.doseUnit
        this[MedicationsTable.intervalMinutes] = medication.intervalMinutes
        this[MedicationsTable.maxDosesPer24h] = medication.maxDosesPer24h
        this[MedicationsTable.daily] = medication.daily
        this[MedicationsTable.archivedAt] = it.archivedAt
        this[MedicationsTable.createdAt] = it.createdAt
        this[MedicationsTable.updatedAt] = now
    }
}

private fun JdbcTransaction.insertEvents(household: HouseholdId, events: List<ConvertedEvent>) {
    EventsTable.batchInsert(events, shouldReturnGeneratedValues = false) {
        val event = it.event
        this[EventsTable.householdId] = household
        this[EventsTable.id] = event.id
        this[EventsTable.personId] = event.personId
        this[EventsTable.type] = event.type.code
        this[EventsTable.startedAt] = event.startedAt
        this[EventsTable.endedAt] = event.endedAt
        this[EventsTable.medicationId] = event.medicationId
        this[EventsTable.details] = event.details.toJson()
        this[EventsTable.enteredBy] = event.enteredBy
        this[EventsTable.createdAt] = it.createdAt
        this[EventsTable.updatedAt] = it.updatedAt
    }
}

private fun JdbcTransaction.insertGrowth(household: HouseholdId, growth: List<ConvertedGrowth>) {
    GrowthMeasurementsTable.batchInsert(growth, shouldReturnGeneratedValues = false) {
        val measurement = it.measurement
        this[GrowthMeasurementsTable.householdId] = household
        this[GrowthMeasurementsTable.id] = measurement.id
        this[GrowthMeasurementsTable.personId] = measurement.personId
        this[GrowthMeasurementsTable.measuredOn] = measurement.measuredOn
        this[GrowthMeasurementsTable.weightG] = measurement.weightG
        this[GrowthMeasurementsTable.lengthMm] = measurement.lengthMm
        this[GrowthMeasurementsTable.headCircumferenceMm] = measurement.headCircumferenceMm
        this[GrowthMeasurementsTable.notes] = measurement.notes
        this[GrowthMeasurementsTable.enteredBy] = it.enteredBy
        this[GrowthMeasurementsTable.createdAt] = it.createdAt
        this[GrowthMeasurementsTable.updatedAt] = it.createdAt
    }
}

private fun JdbcTransaction.insertBags(household: HouseholdId, bags: List<ConvertedBag>) {
    FreezerBagsTable.batchInsert(bags, shouldReturnGeneratedValues = false) {
        val bag = it.bag
        this[FreezerBagsTable.householdId] = household
        this[FreezerBagsTable.id] = bag.id
        this[FreezerBagsTable.reference] = bag.reference
        this[FreezerBagsTable.quantityMl] = bag.quantityMl
        this[FreezerBagsTable.frozenOn] = bag.frozenOn
        this[FreezerBagsTable.expiresOn] = bag.expiresOn
        this[FreezerBagsTable.status] = bag.status.code
        this[FreezerBagsTable.statusAt] = bag.statusAt
        this[FreezerBagsTable.notes] = bag.notes
        this[FreezerBagsTable.enteredBy] = it.enteredBy
        this[FreezerBagsTable.createdAt] = it.createdAt
        this[FreezerBagsTable.updatedAt] = it.createdAt
    }
}
