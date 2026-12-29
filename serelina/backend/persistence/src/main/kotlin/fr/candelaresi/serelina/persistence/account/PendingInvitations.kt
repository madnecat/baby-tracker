package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.schema.AccountsTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update

// L'invitation qui attend la confirmation de l'adresse (B-105 ; migration V004) : `POST /auth/signup`
// avec `invitationToken` la note sur le compte, le lien de confirmation l'utilise (celui du mot de passe
// oublié l'efface sans l'utiliser). Seul le hachage du lien est gardé. À appeler dans `Database.central { … }`.

/** Le hachage de l'invitation notée sur ce compte, ou `null`. */
fun JdbcTransaction.pendingInvitation(accountId: AccountId): String? =
    AccountsTable.select(AccountsTable.pendingInvitationHash).where { AccountsTable.id eq accountId }
        .singleOrNull()?.get(AccountsTable.pendingInvitationHash)

/** Note l'invitation (son hachage) sur un compte pas encore confirmé ; `null` l'efface. */
fun JdbcTransaction.setPendingInvitation(accountId: AccountId, tokenHash: String?) {
    AccountsTable.update({ AccountsTable.id eq accountId }) { it[pendingInvitationHash] = tokenHash }
}

/**
 * Le hachage de l'invitation en attente, effacé du compte au passage (il ne sert qu'une fois).
 * La ligne est verrouillée (`FOR NO KEY UPDATE`, le verrou que prend un `UPDATE`) entre la lecture et l'effacement : deux confirmations
 * simultanées ne lisent pas toutes les deux l'invitation.
 */
fun JdbcTransaction.takePendingInvitation(accountId: AccountId): String? {
    val hash = AccountsTable.select(AccountsTable.pendingInvitationHash)
        .where { AccountsTable.id eq accountId }
        .forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate)
        .singleOrNull()?.get(AccountsTable.pendingInvitationHash)
    if (hash != null) setPendingInvitation(accountId, null)
    return hash
}
