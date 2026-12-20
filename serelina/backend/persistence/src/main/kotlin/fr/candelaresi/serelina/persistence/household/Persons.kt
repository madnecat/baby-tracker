package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.persistence.schema.MembershipsTable
import fr.candelaresi.serelina.persistence.schema.PersonsTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant
import java.time.LocalDate

// Le dépôt des personnes d'un foyer, pour ce qu'en lisent B-103 et B-105 : la liste, et la fiche adulte
// d'un parent. Les enfants (créer, modifier, jour J) viennent avec B-106 (enfants et fonctions).

data class PersonRow(
    val id: PersonId,
    val kind: String,
    val displayName: String,
    val sex: String?,
    val birthDate: LocalDate?,
    val dueDate: LocalDate?,
    /** Le compte du parent à qui est cette fiche adulte ; vide pour un enfant et pour la fiche d'un ancien parent. */
    val accountId: AccountId? = null,
) {
    override fun toString(): String = "PersonRow(id=$id, kind=$kind)"
}

/**
 * Les personnes du foyer déclaré, enfants d'abord, puis par date de création. [childrenOnly] : la vue d'un aidant.
 * Une fiche adulte porte le compte du parent qui l'a (adhésion) ; celle d'un membre retiré ou devenu aidant
 * reste dans le foyer avec ses saisies, sans compte (B-105).
 */
fun JdbcTransaction.listPersons(childrenOnly: Boolean): List<PersonRow> {
    val withOwner = PersonsTable.join(MembershipsTable, JoinType.LEFT, additionalConstraint = {
        (MembershipsTable.householdId eq PersonsTable.householdId) and (MembershipsTable.personId eq PersonsTable.id)
    })
    return withOwner
        .select(
            PersonsTable.id, PersonsTable.kind, PersonsTable.displayName, PersonsTable.sex,
            PersonsTable.birthDate, PersonsTable.dueDate, MembershipsTable.accountId,
        )
        .where { if (childrenOnly) PersonsTable.kind eq "child" else Op.TRUE }
        // 'child' > 'adult' : l'ordre décroissant met les enfants d'abord.
        .orderBy(PersonsTable.kind to SortOrder.DESC, PersonsTable.createdAt to SortOrder.ASC, PersonsTable.id to SortOrder.ASC)
        .map {
            PersonRow(
                id = it[PersonsTable.id],
                kind = it[PersonsTable.kind],
                displayName = it[PersonsTable.displayName],
                sex = it[PersonsTable.sex],
                birthDate = it[PersonsTable.birthDate],
                dueDate = it[PersonsTable.dueDate],
                accountId = it.getOrNull(MembershipsTable.accountId),
            )
        }
}

/** La fiche adulte d'un parent dans le foyer déclaré (ses propres contractions, médicaments, températures). */
fun JdbcTransaction.insertAdultPerson(householdId: HouseholdId, displayName: String, now: Instant): PersonId {
    val person = PersonId.random()
    PersonsTable.insert {
        it[PersonsTable.householdId] = householdId
        it[id] = person
        it[kind] = "adult"
        it[PersonsTable.displayName] = displayName
        it[createdAt] = now
        it[updatedAt] = now
    }
    return person
}
