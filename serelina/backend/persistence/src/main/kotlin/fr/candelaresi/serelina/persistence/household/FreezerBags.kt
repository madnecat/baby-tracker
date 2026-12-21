package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.freezer.BagStatus
import fr.candelaresi.serelina.domain.freezer.FreezerBag
import fr.candelaresi.serelina.persistence.schema.FreezerBagsTable
import fr.candelaresi.serelina.persistence.schema.HouseholdsTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Le congélateur du foyer (B-110 ; base-de-donnees.md, `freezer_bags` et `households.freezer_enabled`), en DSL
// Exposed. Chaque requête filtre aussi le foyer, en plus de la règle par ligne de la base.

/** Une poche telle qu'elle est en base : l'objet métier, qui l'a congelée (`null` : compte supprimé) et quand. */
data class FreezerBagRow(val bag: FreezerBag, val enteredBy: AccountId?, val createdAt: Instant) {
    override fun toString(): String = "FreezerBagRow(id=${bag.id})"
}

/**
 * Le congélateur de ce foyer passe en un seul : deux congélations, décongélations ou annulations simultanées
 * (deux parents, ou un parent et l'aidant) s'enregistrent l'une après l'autre, chacune sur l'état à jour (le
 * numéro suivant, une poche que l'autre vient de décongeler). Verrou jusqu'à la fin de la transaction.
 *
 * SQL en texte : un verrou « conseillé » est une fonction propre à PostgreSQL, que le DSL ne décrit pas
 * (comme `lockAttemptKey`). Pas un verrou de la ligne du foyer : les routes l'ont déjà en partage
 * (`FOR SHARE`), le prendre en exclusif à deux ferait un interblocage.
 */
fun JdbcTransaction.lockFreezer(householdId: HouseholdId) {
    exec("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", listOf(TextColumnType() to "freezer:$householdId")) { }
}

/** Toutes les poches du foyer (au congélateur et historique) : l'objet métier `Freezer` en a besoin pour les numéros. */
fun JdbcTransaction.freezerBags(householdId: HouseholdId): List<FreezerBagRow> =
    FreezerBagsTable.selectAll()
        .where { FreezerBagsTable.householdId eq householdId }
        .map { it.toFreezerBagRow() }

fun JdbcTransaction.insertFreezerBag(householdId: HouseholdId, bag: FreezerBag, enteredBy: AccountId, now: Instant) {
    FreezerBagsTable.insert {
        it[FreezerBagsTable.householdId] = householdId
        it[id] = bag.id
        it[FreezerBagsTable.enteredBy] = enteredBy
        it[createdAt] = now
        it[reference] = bag.reference
        it[quantityMl] = bag.quantityMl
        it[frozenOn] = bag.frozenOn
        it[expiresOn] = bag.expiresOn
        it[status] = bag.status.code
        it[statusAt] = bag.statusAt
        it[notes] = bag.notes
        it[updatedAt] = now
    }
}

/**
 * Enregistre les poches changées par l'objet métier (modifier, jeter, décongeler, annuler), dans l'ordre
 * donné : une annulation qui remet une poche au congélateur passe par l'index « un numéro par poche congelée ».
 */
fun JdbcTransaction.saveFreezerBags(householdId: HouseholdId, bags: List<FreezerBag>, now: Instant) {
    for (bag in bags) {
        FreezerBagsTable.update({ (FreezerBagsTable.householdId eq householdId) and (FreezerBagsTable.id eq bag.id) }) {
            it[reference] = bag.reference
            it[quantityMl] = bag.quantityMl
            it[frozenOn] = bag.frozenOn
            it[expiresOn] = bag.expiresOn
            it[status] = bag.status.code
            it[statusAt] = bag.statusAt
            it[notes] = bag.notes
            it[updatedAt] = now
        }
    }
}

/** Active ou coupe le congélateur du foyer. Vrai si l'interrupteur a changé. */
fun JdbcTransaction.setFreezerEnabled(householdId: HouseholdId, enabled: Boolean, now: Instant): Boolean =
    HouseholdsTable.update({ (HouseholdsTable.id eq householdId) and (HouseholdsTable.freezerEnabled neq enabled) }) {
        it[freezerEnabled] = enabled
        it[updatedAt] = now
    } > 0

private fun ResultRow.toFreezerBagRow() = FreezerBagRow(
    bag = FreezerBag(
        id = this[FreezerBagsTable.id],
        reference = this[FreezerBagsTable.reference],
        quantityMl = this[FreezerBagsTable.quantityMl],
        frozenOn = this[FreezerBagsTable.frozenOn],
        expiresOn = this[FreezerBagsTable.expiresOn],
        status = BagStatus.trusted(this[FreezerBagsTable.status]),
        statusAt = this[FreezerBagsTable.statusAt],
        notes = this[FreezerBagsTable.notes],
    ),
    enteredBy = this[FreezerBagsTable.enteredBy],
    createdAt = this[FreezerBagsTable.createdAt],
)
