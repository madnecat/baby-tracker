package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.mail.EmailToken
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.EmailLinkValidity
import fr.candelaresi.serelina.persistence.account.EmailTokenPurpose
import fr.candelaresi.serelina.persistence.account.consumeEmailToken
import fr.candelaresi.serelina.persistence.account.deleteExpiredEmailTokens
import fr.candelaresi.serelina.persistence.account.findValidEmailToken
import fr.candelaresi.serelina.persistence.account.insertEmailToken
import fr.candelaresi.serelina.persistence.account.revokeEmailTokens
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toJavaDuration

/**
 * Les liens envoyés par e-mail (confirmation d'adresse, mot de passe oublié) : en créer un, le vérifier,
 * l'utiliser (docs/v1/tests.md, « Liens à usage unique »). Un seul endroit sait qu'on ne garde que le
 * hachage du jeton, et quelle durée va avec quel lien.
 *
 * Ces fonctions tournent dans la transaction du service appelant.
 */
internal object EmailLinks {
    /**
     * Un nouveau lien pour ce compte ; ceux qu'il avait déjà pour le même usage ne marchent plus.
     * Le jeton est tiré par l'appelant ([EmailToken.generate]) : il le tire aussi quand il n'y a pas de compte,
     * pour que la réponse prenne le même temps.
     */
    fun JdbcTransaction.issueLink(accountId: AccountId, purpose: EmailTokenPurpose, token: String, now: Instant) {
        deleteExpiredEmailTokens(now)
        revokeEmailTokens(accountId, purpose, now)
        insertEmailToken(EmailToken.hash(token), accountId, purpose, now.plus(validity(purpose).toJavaDuration()), now)
    }

    /** Le compte que vise le lien, s'il est encore valable, sans l'utiliser. */
    fun JdbcTransaction.peekLink(token: String, purpose: EmailTokenPurpose, now: Instant): AccountId? =
        if (EmailToken.isWellFormed(token)) findValidEmailToken(EmailToken.hash(token), purpose, now) else null

    /** Utilise le lien (une seule fois, garanti par la base) : le compte qu'il vise, ou `null`. */
    fun JdbcTransaction.consumeLink(token: String, purpose: EmailTokenPurpose, now: Instant): AccountId? =
        if (EmailToken.isWellFormed(token)) consumeEmailToken(EmailToken.hash(token), purpose, now) else null

    private fun validity(purpose: EmailTokenPurpose): Duration = when (purpose) {
        EmailTokenPurpose.VERIFY_EMAIL -> EmailLinkValidity.ADDRESS_VERIFICATION
        EmailTokenPurpose.RESET_PASSWORD -> EmailLinkValidity.PASSWORD_RESET
    }
}
