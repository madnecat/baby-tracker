package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.domain.person.Sex
import fr.candelaresi.serelina.persistence.schema.MembershipsTable
import fr.candelaresi.serelina.persistence.schema.PersonsTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant
import java.time.LocalDate
import org.jetbrains.exposed.v1.jdbc.update

// Le dépôt des personnes d'un foyer telles que l'API les liste (B-103, B-105, B-106) : enfants et fiches
// adultes, avec leurs fonctions activées. Les valeurs fermées (sorte, sexe, courbes OMS) sortent typées :
// la base les a déjà vérifiées (contraintes CHECK). Créer, modifier un enfant, le jour J : `Children.kt`.

data class PersonRow(
    val id: PersonId,
    val kind: PersonKind,
    /** Vide seulement pour un enfant « à venir » sans prénom (B-106). */
    val displayName: String?,
    val sex: Sex?,
    val birthDate: LocalDate?,
    val dueDate: LocalDate?,
    /** Le compte du parent à qui est cette fiche adulte ; vide pour un enfant et pour la fiche d'un ancien parent. */
    val accountId: AccountId? = null,
    /** Courbes OMS choisies pour un enfant de sexe « non précisé » (H4.7). */
    val growthReference: GrowthReference? = null,
    /** Les fonctions à la carte activées, dans l'ordre de [Feature] (B-106). */
    val features: List<Feature> = emptyList(),
) {
    override fun toString(): String = "PersonRow(id=$id, kind=$kind)"
}

/**
 * Les personnes du foyer déclaré, enfants d'abord, puis par date de création. [childrenOnly] : la vue d'un aidant.
 * Une fiche adulte porte le compte du parent qui l'a (adhésion) ; celle d'un membre retiré ou devenu aidant
 * reste dans le foyer avec ses saisies, sans compte (B-105). Chacune vient avec ses fonctions activées.
 */
fun JdbcTransaction.listPersons(householdId: HouseholdId, childrenOnly: Boolean): List<PersonRow> {
    val features = enabledFeaturesByPerson(householdId)
    return personsQuery(householdId) { if (childrenOnly) PersonsTable.kind eq PersonKind.CHILD.code else Op.TRUE }
        .map { it.copy(features = features[it.id].orEmpty()) }
}

/** Une personne du foyer déclaré, avec ses fonctions ; `null` si elle n'existe pas. */
fun JdbcTransaction.findPerson(householdId: HouseholdId, personId: PersonId): PersonRow? =
    personsQuery(householdId) { PersonsTable.id eq personId }.singleOrNull()?.let { it.copy(features = enabledFeaturesOf(householdId, personId)) }

/** Les personnes du foyer (filtré en plus de la règle par ligne), avec le compte d'une fiche adulte. */
private fun JdbcTransaction.personsQuery(householdId: HouseholdId, filter: () -> Op<Boolean>): List<PersonRow> {
    val withOwner = PersonsTable.join(MembershipsTable, JoinType.LEFT, additionalConstraint = {
        (MembershipsTable.householdId eq PersonsTable.householdId) and (MembershipsTable.personId eq PersonsTable.id)
    })
    return withOwner
        .select(
            PersonsTable.id, PersonsTable.kind, PersonsTable.displayName, PersonsTable.sex,
            PersonsTable.birthDate, PersonsTable.dueDate, PersonsTable.growthReference, MembershipsTable.accountId,
        )
        .where { (PersonsTable.householdId eq householdId) and filter() }
        // 'child' > 'adult' : l'ordre décroissant met les enfants d'abord.
        .orderBy(PersonsTable.kind to SortOrder.DESC, PersonsTable.createdAt to SortOrder.ASC, PersonsTable.id to SortOrder.ASC)
        .map {
            PersonRow(
                id = it[PersonsTable.id],
                kind = PersonKind.trusted(it[PersonsTable.kind]),
                displayName = it[PersonsTable.displayName],
                sex = it[PersonsTable.sex]?.let(Sex::trusted),
                birthDate = it[PersonsTable.birthDate],
                dueDate = it[PersonsTable.dueDate],
                accountId = it.getOrNull(MembershipsTable.accountId),
                growthReference = it[PersonsTable.growthReference]?.let(GrowthReference::trusted),
            )
        }
}

/**
 * La fiche adulte d'un parent dans le foyer déclaré (ses propres contractions, médicaments, températures),
 * avec ses fonctions d'office ([Feature.ADULT_DEFAULTS], B-106). Sert à l'inscription, à un parent qui rejoint
 * un foyer ou qui le redevient, et à l'import de la 0.20.
 */
fun JdbcTransaction.insertAdultPerson(householdId: HouseholdId, displayName: String, now: Instant): PersonId {
    val person = PersonId.random()
    PersonsTable.insert {
        it[PersonsTable.householdId] = householdId
        it[id] = person
        it[kind] = PersonKind.ADULT.code
        it[PersonsTable.displayName] = displayName
        it[createdAt] = now
        it[updatedAt] = now
    }
    enableUnsetFeatures(householdId, person, Feature.ADULT_DEFAULTS, now)
    return person
}

/** Le prénom d'une fiche adulte suit celui du compte (B-113) : aucune autre route ne le change. */
fun JdbcTransaction.renameAdultPerson(householdId: HouseholdId, personId: PersonId, displayName: String, now: Instant) {
    PersonsTable.update({ isAdult(householdId, personId) }) {
        it[PersonsTable.displayName] = displayName
        it[updatedAt] = now
    }
}

/**
 * Supprime une fiche adulte et, par les clés étrangères, ses saisies, médicaments et fonctions : les données de
 * santé d'un parent partent avec son compte (décision de Thomas du 2026-12-21, B-113).
 */
fun JdbcTransaction.deleteAdultPerson(householdId: HouseholdId, personId: PersonId) {
    PersonsTable.deleteWhere { isAdult(householdId, personId) }
}

private fun isAdult(householdId: HouseholdId, personId: PersonId) =
    (PersonsTable.householdId eq householdId) and (PersonsTable.id eq personId) and (PersonsTable.kind eq PersonKind.ADULT.code)
