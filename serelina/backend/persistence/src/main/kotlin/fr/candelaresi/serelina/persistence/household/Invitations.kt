package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.InvitationId
import fr.candelaresi.serelina.domain.household.Invitation
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.instant
import fr.candelaresi.serelina.persistence.queryList
import fr.candelaresi.serelina.persistence.queryOne
import fr.candelaresi.serelina.persistence.update
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.sql.ResultSet
import java.time.Instant
import java.util.UUID

// Le dépôt des invitations : la table `invitations` (B-105 ; base-de-donnees.md). Seul le hachage du
// lien est stocké. On lit celles du foyer déclaré, ou celle dont on tient le lien (règle `lecture`, V003) ;
// écrire exige le foyer déclaré.

private const val INVITATION_COLUMNS = "i.id, i.household_id, i.role, i.created_at, i.expires_at, i.used_at, i.revoked_at"

private fun ResultSet.toInvitation() = Invitation(
    id = InvitationId(getObject("id", UUID::class.java)),
    householdId = HouseholdId(getObject("household_id", UUID::class.java)),
    role = Role.trusted(getString("role")),
    createdAt = checkNotNull(instant("created_at")),
    expiresAt = checkNotNull(instant("expires_at")),
    usedAt = instant("used_at"),
    revokedAt = instant("revoked_at"),
)

/** Une invitation lue par son lien, avec le prénom de qui l'a créée (vide si ce compte a été supprimé). */
data class InvitationByToken(val invitation: Invitation, val inviterName: String?) {
    override fun toString(): String = "InvitationByToken(id=${invitation.id})"
}

/** Une nouvelle invitation dans le foyer déclaré, créée par [enteredBy]. */
fun JdbcTransaction.insertInvitation(invitation: Invitation, tokenHash: String, enteredBy: AccountId) {
    update(
        """INSERT INTO invitations (household_id, id, token_hash, role, entered_by, expires_at, created_at)
           VALUES (?, ?, ?, ?, ?, ?, ?)""",
        invitation.householdId.value, invitation.id.value, tokenHash, invitation.role.code, enteredBy.value,
        invitation.expiresAt, invitation.createdAt,
    )
}

/** Les invitations encore en attente du foyer déclaré, la plus ancienne d'abord (H5.1). */
fun JdbcTransaction.listPendingInvitations(householdId: HouseholdId, now: Instant): List<Invitation> =
    queryList(
        """SELECT $INVITATION_COLUMNS FROM invitations i
           WHERE i.household_id = ? AND i.used_at IS NULL AND i.revoked_at IS NULL AND i.expires_at > ?
           ORDER BY i.created_at, i.id""",
        householdId.value, now,
    ) { it.toInvitation() }

/** Annule une invitation en attente du foyer déclaré. Vrai si elle l'était encore. */
fun JdbcTransaction.revokeInvitation(householdId: HouseholdId, id: InvitationId, now: Instant): Boolean =
    update(
        """UPDATE invitations SET revoked_at = ?
           WHERE household_id = ? AND id = ? AND used_at IS NULL AND revoked_at IS NULL AND expires_at > ?""",
        now, householdId.value, id.value, now,
    ) == 1

/**
 * Annule les invitations en attente créées par [enteredBy] dans le foyer déclaré : un parent retiré ou
 * passé aidant ne peut plus faire entrer personne (ni revenir lui-même) par un lien créé avant.
 */
fun JdbcTransaction.revokeInvitationsBy(householdId: HouseholdId, enteredBy: AccountId, now: Instant): Int =
    update(
        """UPDATE invitations SET revoked_at = ?
           WHERE household_id = ? AND entered_by = ? AND used_at IS NULL AND revoked_at IS NULL AND expires_at > ?""",
        now, householdId.value, enteredBy.value, now,
    )

/**
 * L'invitation de ce lien, quel que soit son état, avant de connaître son foyer. Déclare le hachage du
 * lien pour le reste de la transaction : la règle par ligne ne montre que cette invitation (V003).
 */
fun JdbcTransaction.findInvitationByToken(tokenHash: String): InvitationByToken? {
    declare(Database.INVITATION_TOKEN_SETTING, tokenHash)
    return queryOne(
        """SELECT $INVITATION_COLUMNS, a.display_name AS inviter_name
           FROM invitations i LEFT JOIN accounts a ON a.id = i.entered_by
           WHERE i.token_hash = ?""",
        tokenHash,
    ) { InvitationByToken(it.toInvitation(), it.getString("inviter_name")) }
}

/**
 * Utilise l'invitation (une seule fois, garanti par la base : point 9 de « Sécurité du modèle ») dans
 * le foyer déclaré. Une seule requête, qui ne réussit que si elle n'est ni utilisée, ni annulée, ni
 * expirée : deux clics simultanés ne passent pas tous les deux. Le rôle de l'invitation, ou `null`.
 */
fun JdbcTransaction.consumeInvitation(householdId: HouseholdId, tokenHash: String, accountId: AccountId, now: Instant): Role? =
    queryOne(
        """UPDATE invitations SET used_at = ?, used_by = ?
           WHERE household_id = ? AND token_hash = ? AND used_at IS NULL AND revoked_at IS NULL AND expires_at > ?
           RETURNING role""",
        now, accountId.value, householdId.value, tokenHash, now,
    ) { Role.trusted(it.getString("role")) }
