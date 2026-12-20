package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.queryOne
import fr.candelaresi.serelina.persistence.update
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

// L'invitation qui attend la confirmation de l'adresse (B-105 ; migration V004) : `POST /auth/signup`
// avec `invitationToken` la note sur le compte, le lien de confirmation (ou du mot de passe oublié)
// l'utilise. Seul le hachage du lien est gardé. À appeler dans `Database.central { … }`.

/** Note l'invitation (son hachage) sur un compte pas encore confirmé ; `null` l'efface. */
fun JdbcTransaction.setPendingInvitation(accountId: AccountId, tokenHash: String?) {
    update("UPDATE accounts SET pending_invitation_hash = ? WHERE id = ?", tokenHash, accountId.value)
}

/** Le hachage de l'invitation en attente, effacé du compte au passage (il ne sert qu'une fois). */
fun JdbcTransaction.takePendingInvitation(accountId: AccountId): String? =
    queryOne(
        """UPDATE accounts a SET pending_invitation_hash = NULL
           FROM (SELECT id, pending_invitation_hash FROM accounts WHERE id = ? FOR UPDATE) old
           WHERE a.id = old.id
           RETURNING old.pending_invitation_hash""",
        accountId.value,
    ) { it.getString(1) }
