package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.InvitationId
import fr.candelaresi.serelina.domain.household.Invitation
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.schema.AccountsTable
import fr.candelaresi.serelina.persistence.schema.InvitationsTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.updateReturning
import java.time.Instant

// Le dépôt des invitations : la table `invitations` (B-105 ; base-de-donnees.md). Seul le hachage du
// lien est stocké. On lit celles du foyer déclaré, ou celle dont on tient le lien (règle `lecture`, V003) ;
// écrire exige le foyer déclaré.

private fun ResultRow.toInvitation() = Invitation(
    id = this[InvitationsTable.id],
    householdId = this[InvitationsTable.householdId],
    role = this[InvitationsTable.role],
    createdAt = this[InvitationsTable.createdAt],
    expiresAt = this[InvitationsTable.expiresAt],
    usedAt = this[InvitationsTable.usedAt],
    revokedAt = this[InvitationsTable.revokedAt],
)

/** Une invitation lue par son lien, avec le prénom de qui l'a créée (vide si ce compte a été supprimé). */
data class InvitationByToken(val invitation: Invitation, val inviterName: String?) {
    override fun toString(): String = "InvitationByToken(id=${invitation.id})"
}

/** Une invitation encore en attente : ni utilisée, ni annulée, ni expirée. */
private fun pending(now: Instant): Op<Boolean> =
    InvitationsTable.usedAt.isNull() and InvitationsTable.revokedAt.isNull() and (InvitationsTable.expiresAt greater now)

/** Une nouvelle invitation dans le foyer déclaré, créée par [enteredBy]. */
fun JdbcTransaction.insertInvitation(invitation: Invitation, tokenHash: String, enteredBy: AccountId) {
    InvitationsTable.insert {
        it[householdId] = invitation.householdId
        it[id] = invitation.id
        it[InvitationsTable.tokenHash] = tokenHash
        it[role] = invitation.role
        it[InvitationsTable.enteredBy] = enteredBy
        it[expiresAt] = invitation.expiresAt
        it[createdAt] = invitation.createdAt
    }
}

/** Les invitations encore en attente du foyer déclaré, la plus ancienne d'abord (H5.1). */
fun JdbcTransaction.listPendingInvitations(householdId: HouseholdId, now: Instant): List<Invitation> =
    InvitationsTable.selectAll()
        .where { (InvitationsTable.householdId eq householdId) and pending(now) }
        .orderBy(InvitationsTable.createdAt to SortOrder.ASC, InvitationsTable.id to SortOrder.ASC)
        .map { it.toInvitation() }

/** Annule une invitation en attente du foyer déclaré. Vrai si elle l'était encore. */
fun JdbcTransaction.revokeInvitation(householdId: HouseholdId, id: InvitationId, now: Instant): Boolean =
    InvitationsTable.update({ (InvitationsTable.householdId eq householdId) and (InvitationsTable.id eq id) and pending(now) }) {
        it[revokedAt] = now
    } == 1

/**
 * Annule les invitations en attente créées par [enteredBy] dans le foyer déclaré : un parent retiré ou
 * passé aidant ne peut plus faire entrer personne (ni revenir lui-même) par un lien créé avant.
 */
fun JdbcTransaction.revokeInvitationsBy(householdId: HouseholdId, enteredBy: AccountId, now: Instant): Int =
    InvitationsTable.update({
        (InvitationsTable.householdId eq householdId) and (InvitationsTable.enteredBy eq enteredBy) and pending(now)
    }) {
        it[revokedAt] = now
    }

/**
 * L'invitation de ce lien, quel que soit son état, avant de connaître son foyer. Déclare le hachage du
 * lien pour le reste de la transaction : la règle par ligne ne montre que cette invitation (V003).
 */
fun JdbcTransaction.findInvitationByToken(tokenHash: String): InvitationByToken? {
    declare(Database.INVITATION_TOKEN_SETTING, tokenHash)
    return InvitationsTable.join(AccountsTable, JoinType.LEFT, onColumn = InvitationsTable.enteredBy, otherColumn = AccountsTable.id)
        // Seulement le prénom de l'invitant : ni son e-mail ni son mot de passe haché (route publique).
        .select(InvitationsTable.columns + AccountsTable.displayName)
        .where { InvitationsTable.tokenHash eq tokenHash }
        .singleOrNull()
        ?.let { InvitationByToken(it.toInvitation(), it.getOrNull(AccountsTable.displayName)) }
}

/**
 * Utilise l'invitation (une seule fois, garanti par la base : point 9 de « Sécurité du modèle ») dans
 * le foyer déclaré. Une seule requête (`UPDATE … RETURNING`), qui ne réussit que si elle n'est ni
 * utilisée, ni annulée, ni expirée : deux clics simultanés ne passent pas tous les deux. Le rôle de
 * l'invitation, ou `null`.
 */
fun JdbcTransaction.consumeInvitation(householdId: HouseholdId, tokenHash: String, accountId: AccountId, now: Instant): Role? =
    InvitationsTable.updateReturning(
        listOf(InvitationsTable.role),
        where = { (InvitationsTable.householdId eq householdId) and (InvitationsTable.tokenHash eq tokenHash) and pending(now) },
    ) {
        it[usedAt] = now
        it[usedBy] = accountId
    }.singleOrNull()?.get(InvitationsTable.role)
