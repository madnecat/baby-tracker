package fr.candelaresi.serelina.persistence.account

import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.util.UUID

// La table `accounts` (niveau central, sans règle par ligne : base-de-donnees.md). Utilisé par B-103
// (comptes et connexion par e-mail). À appeler dans `Database.central { … }`.

/** Un compte, tel que la connexion en a besoin. Le hachage du mot de passe n'est jamais affiché. */
data class AccountRow(
    val id: UUID,
    val email: String,
    val emailVerifiedAt: Instant?,
    val passwordHash: String,
    val displayName: String,
    val language: String,
    val units: String,
    val theme: String?,
    val healthConsentAt: Instant?,
    val blockedAt: Instant?,
) {
    val isVerified: Boolean get() = emailVerifiedAt != null
    val isBlocked: Boolean get() = blockedAt != null

    override fun toString(): String = "AccountRow(id=$id)"
}

private const val ACCOUNT_COLUMNS =
    "id, email, email_verified_at, password_hash, display_name, language, units, theme, health_consent_at, blocked_at"

private fun java.sql.ResultSet.toAccount() = AccountRow(
    id = getObject("id", UUID::class.java),
    email = getString("email"),
    emailVerifiedAt = instant("email_verified_at"),
    passwordHash = getString("password_hash"),
    displayName = getString("display_name"),
    language = getString("language"),
    units = getString("units"),
    theme = getString("theme"),
    healthConsentAt = instant("health_consent_at"),
    blockedAt = instant("blocked_at"),
)

/** Le compte de cette adresse, sans tenir compte des majuscules (index `accounts_email_key`). */
fun JdbcTransaction.findAccountByEmail(email: String): AccountRow? =
    queryOne("SELECT $ACCOUNT_COLUMNS FROM accounts WHERE lower(email) = lower(?)", email) { it.toAccount() }

fun JdbcTransaction.findAccount(id: UUID): AccountRow? =
    queryOne("SELECT $ACCOUNT_COLUMNS FROM accounts WHERE id = ?", id) { it.toAccount() }

/**
 * Un compte pas encore confirmé, créé par l'inscription. Le consentement santé est noté maintenant :
 * l'inscription l'exige (case non pré-cochée).
 */
fun JdbcTransaction.insertUnverifiedAccount(
    email: String,
    passwordHash: String,
    displayName: String,
    language: String,
    now: Instant,
): UUID {
    val id = UUID.randomUUID()
    update(
        """INSERT INTO accounts (id, email, password_hash, display_name, language, health_consent_at, created_at, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
        id, email, passwordHash, displayName, language, now, now, now,
    )
    return id
}

/**
 * Nouvelle inscription sur une adresse pas encore confirmée : elle remplace le prénom, le mot de passe
 * et la langue (api.md : personne ne peut bloquer une adresse en l'inscrivant sans la confirmer).
 * Sans effet sur un compte confirmé.
 */
fun JdbcTransaction.replaceUnverifiedAccount(id: UUID, passwordHash: String, displayName: String, language: String, now: Instant): Boolean =
    update(
        """UPDATE accounts SET password_hash = ?, display_name = ?, language = ?, health_consent_at = ?, updated_at = ?
           WHERE id = ? AND email_verified_at IS NULL""",
        passwordHash, displayName, language, now, now, id,
    ) == 1

/** L'adresse est confirmée (le lien de l'e-mail l'a prouvée). Ne change rien si elle l'était déjà. */
fun JdbcTransaction.markEmailVerified(id: UUID, now: Instant) {
    update("UPDATE accounts SET email_verified_at = ?, updated_at = ? WHERE id = ? AND email_verified_at IS NULL", now, now, id)
}

fun JdbcTransaction.updatePasswordHash(id: UUID, passwordHash: String, now: Instant) {
    update("UPDATE accounts SET password_hash = ?, updated_at = ? WHERE id = ?", passwordHash, now, id)
}

/**
 * Supprime les comptes jamais confirmés dont aucun lien de confirmation n'est encore valable
 * (api.md : « supprimé quand son lien expire, au prochain passage du serveur », sans tâche planifiée).
 * Ils n'ont ni foyer ni donnée : le foyer n'est créé qu'à la confirmation. Au plus [limit] à la fois.
 */
fun JdbcTransaction.deleteAbandonedAccounts(now: Instant, limit: Int = 100): Int =
    update(
        """DELETE FROM accounts WHERE id IN (
               SELECT a.id FROM accounts a
               WHERE a.email_verified_at IS NULL
                 AND NOT EXISTS (
                     SELECT 1 FROM email_tokens t
                     WHERE t.account_id = a.id AND t.purpose = 'verify_email' AND t.used_at IS NULL AND t.expires_at > ?)
               LIMIT ?)""",
        now, limit,
    )

/** Vrai si le compte est dans la table `admins` (remplie à la main sur le serveur). */
fun JdbcTransaction.isAdmin(id: UUID): Boolean =
    queryOne("SELECT 1 FROM admins WHERE account_id = ?", id) { true } ?: false
