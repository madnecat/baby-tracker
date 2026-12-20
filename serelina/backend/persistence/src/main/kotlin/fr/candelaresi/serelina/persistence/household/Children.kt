package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Child
import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.domain.person.Sex
import fr.candelaresi.serelina.persistence.schema.PersonsTable
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Le dépôt des enfants (B-106 ; api.md « Personnes et fonctions à la carte ») : lire, créer, modifier,
// supprimer un enfant du foyer déclaré. Les règles (né ou à venir, prénom, dates) sont dans l'objet métier
// [Child] ; ici, seulement la lecture et l'écriture de la table `persons`. Chaque requête filtre le foyer
// en plus de la règle par ligne (base-de-donnees.md, « Sécurité du modèle », point 1).

/**
 * L'enfant [personId] du foyer déclaré, verrouillé jusqu'à la fin de la transaction (`FOR UPDATE`) :
 * deux modifications du même enfant passent l'une après l'autre. `null` s'il n'existe pas, ou si c'est
 * une fiche adulte (les routes des enfants ne la touchent pas).
 */
fun JdbcTransaction.lockChild(householdId: HouseholdId, personId: PersonId): Child? =
    PersonsTable.selectAll()
        .where { isChild(householdId) and (PersonsTable.id eq personId) }
        .forUpdate()
        .singleOrNull()
        ?.let {
            Child(
                id = it[PersonsTable.id],
                displayName = it[PersonsTable.displayName],
                // Un enfant a toujours un sexe quand l'API l'a créé ; une ligne d'avant (migration) sans sexe vaut « non précisé ».
                sex = it[PersonsTable.sex]?.let(Sex::trusted) ?: Sex.UNSPECIFIED,
                birthDate = it[PersonsTable.birthDate],
                dueDate = it[PersonsTable.dueDate],
                growthReference = it[PersonsTable.growthReference]?.let(GrowthReference::trusted),
            )
        }

fun JdbcTransaction.insertChild(householdId: HouseholdId, child: Child, now: Instant) {
    PersonsTable.insert {
        it[PersonsTable.householdId] = householdId
        it[id] = child.id
        it[kind] = PersonKind.CHILD.code
        it[createdAt] = now
        writeChild(it, child, now)
    }
}

fun JdbcTransaction.updateChild(householdId: HouseholdId, child: Child, now: Instant) {
    PersonsTable.update({ isChild(householdId) and (PersonsTable.id eq child.id) }) { writeChild(it, child, now) }
}

private fun writeChild(row: UpdateBuilder<*>, child: Child, now: Instant) {
    row[PersonsTable.displayName] = child.displayName
    row[PersonsTable.sex] = child.sex.code
    row[PersonsTable.birthDate] = child.birthDate
    row[PersonsTable.dueDate] = child.dueDate
    row[PersonsTable.growthReference] = child.growthReference?.code
    row[PersonsTable.updatedAt] = now
}

/**
 * Supprime l'enfant et, par les clés étrangères `ON DELETE CASCADE` (V002), ses saisies, médicaments,
 * mesures et fonctions. La personne affichée qui le désignait redevient vide (`ON DELETE SET NULL`).
 */
fun JdbcTransaction.deleteChild(householdId: HouseholdId, personId: PersonId) {
    PersonsTable.deleteWhere { isChild(householdId) and (id eq personId) }
}

/**
 * Le nombre d'enfants encore « à venir » dans le foyer, ces lignes verrouillées jusqu'à la fin de la
 * transaction : deux jours J en même temps (jumeaux) passent l'un après l'autre, et le second voit que
 * plus aucun enfant n'est attendu.
 */
fun JdbcTransaction.lockExpectedChildren(householdId: HouseholdId): Int =
    PersonsTable.select(PersonsTable.id)
        .where { isChild(householdId) and PersonsTable.birthDate.isNull() }
        .forUpdate()
        // Pas de `count()` : PostgreSQL refuse `FOR UPDATE` avec un COUNT(*).
        .toList()
        .size

private fun isChild(householdId: HouseholdId) = (PersonsTable.householdId eq householdId) and (PersonsTable.kind eq PersonKind.CHILD.code)
