package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.schema.PersonFeaturesTable
import fr.candelaresi.serelina.persistence.schema.PersonsTable
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import java.time.Instant

// Le dépôt des fonctions à la carte (B-106 ; base-de-donnees.md, table `person_features`), dans le foyer
// déclaré (et toujours filtré sur lui, en plus de la règle par ligne). Une ligne par personne et par
// fonction déjà choisie ; pas de ligne : jamais activée. Désactiver garde la ligne (`enabled = false`) :
// les saisies sont cachées, jamais effacées.

/** Les fonctions activées de chaque personne du foyer déclaré, dans l'ordre de [Feature]. */
fun JdbcTransaction.enabledFeaturesByPerson(householdId: HouseholdId): Map<PersonId, List<Feature>> = enabledFeaturesWhere(householdId, null)

/** Les fonctions activées de [personId], dans l'ordre de [Feature]. */
fun JdbcTransaction.enabledFeaturesOf(householdId: HouseholdId, personId: PersonId): List<Feature> =
    enabledFeaturesWhere(householdId, personId)[personId].orEmpty()

private fun JdbcTransaction.enabledFeaturesWhere(householdId: HouseholdId, personId: PersonId?): Map<PersonId, List<Feature>> =
    PersonFeaturesTable.select(PersonFeaturesTable.personId, PersonFeaturesTable.feature)
        .where {
            val onePerson = if (personId == null) Op.TRUE else PersonFeaturesTable.personId eq personId
            (PersonFeaturesTable.householdId eq householdId) and (PersonFeaturesTable.enabled eq true) and onePerson
        }
        .groupBy({ it[PersonFeaturesTable.personId] }, { Feature.trusted(it[PersonFeaturesTable.feature]) })
        .mapValues { (_, features) -> features.sortedBy { it.ordinal } }

/** Active ou désactive une fonction (`PUT …/features/{feature}`). */
fun JdbcTransaction.setFeature(householdId: HouseholdId, personId: PersonId, feature: Feature, enabled: Boolean, now: Instant) {
    PersonFeaturesTable.upsert {
        it[PersonFeaturesTable.householdId] = householdId
        it[PersonFeaturesTable.personId] = personId
        it[PersonFeaturesTable.feature] = feature.code
        it[PersonFeaturesTable.enabled] = enabled
        it[changedAt] = now
    }
}

/**
 * Active [features] pour cette personne, **sauf celles déjà choisies** (activées ou désactivées) : un
 * choix fait avant le jour J n'est pas annulé. `ON CONFLICT DO NOTHING`.
 */
fun JdbcTransaction.enableUnsetFeatures(householdId: HouseholdId, personId: PersonId, features: List<Feature>, now: Instant) {
    PersonFeaturesTable.batchInsert(features, ignore = true, shouldReturnGeneratedValues = false) { feature ->
        this[PersonFeaturesTable.householdId] = householdId
        this[PersonFeaturesTable.personId] = personId
        this[PersonFeaturesTable.feature] = feature.code
        this[PersonFeaturesTable.enabled] = true
        this[PersonFeaturesTable.changedAt] = now
    }
}

/** Désactive [feature] sur toutes les fiches adultes du foyer déclaré qui l'avaient activée (après le jour J). */
fun JdbcTransaction.disableForAdults(householdId: HouseholdId, feature: Feature, now: Instant) {
    val adults = PersonsTable.select(PersonsTable.id)
        .where { (PersonsTable.householdId eq householdId) and (PersonsTable.kind eq PersonKind.ADULT.code) }
    PersonFeaturesTable.update({
        (PersonFeaturesTable.householdId eq householdId) and (PersonFeaturesTable.feature eq feature.code) and (PersonFeaturesTable.enabled eq true) and
            (PersonFeaturesTable.personId inSubQuery adults)
    }) {
        it[enabled] = false
        it[changedAt] = now
    }
}
