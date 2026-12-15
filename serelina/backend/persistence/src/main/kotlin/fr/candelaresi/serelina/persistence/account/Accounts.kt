package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.EmailAddress
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.sql.ResultSet
import java.time.Instant
import java.util.UUID

// Le dépôt des comptes : la table `accounts` (niveau central, sans règle par ligne : base-de-donnees.md).
// Il charge et enregistre l'objet métier `Account` (backend/domain) ; les règles sont dans l'objet.
// À appeler dans `Database.central { … }`.

// `signup_replaced` : pas encore confirmé, et modifié depuis sa création (seule une nouvelle inscription
// modifie un compte non confirmé).
private const val ACCOUNT_COLUMNS =
    "id, email, email_verified_at, password_hash, display_name, language, units, theme, health_consent_at, blocked_at, " +
        "(email_verified_at IS NULL AND updated_at > created_at) AS signup_replaced"

private fun ResultSet.toAccount() = Account(
    id = AccountId(getObject("id", UUID::class.java)),
    email = EmailAddress.trusted(getString("email")),
    emailVerifiedAt = instant("email_verified_at"),
    passwordHash = getString("password_hash"),
    displayName = getString("display_name"),
    language = getString("language"),
    units = getString("units"),
    theme = getString("theme"),
    healthConsentAt = instant("health_consent_at"),
    blockedAt = instant("blocked_at"),
    signupReplaced = getBoolean("signup_replaced"),
)

/** Le compte de cette adresse, sans tenir compte des majuscules (index `accounts_email_key`). */
fun JdbcTransaction.findAccountByEmail(email: EmailAddress): Account? =
    queryOne("SELECT $ACCOUNT_COLUMNS FROM accounts WHERE lower(email) = lower(?)", email.value) { it.toAccount() }

fun JdbcTransaction.findAccount(id: AccountId): Account? =
    queryOne("SELECT $ACCOUNT_COLUMNS FROM accounts WHERE id = ?", id.value) { it.toAccount() }

/** Un nouveau compte (`Account.signup`). */
fun JdbcTransaction.insertAccount(account: Account, now: Instant) {
    update(
        """INSERT INTO accounts (id, email, email_verified_at, password_hash, display_name, language, health_consent_at, created_at, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        account.id.value, account.email.value, account.emailVerifiedAt, account.passwordHash, account.displayName,
        account.language, account.healthConsentAt, now, now,
    )
}

/**
 * Enregistre ce que l'inscription et la confirmation changent : prénom, mot de passe, langue,
 * consentement, confirmation. L'adresse, le blocage et les réglages ne bougent pas ici.
 * `email_verified_at` ne revient jamais à vide (COALESCE).
 */
fun JdbcTransaction.saveAccount(account: Account, now: Instant) {
    update(
        """UPDATE accounts SET password_hash = ?, display_name = ?, language = ?, health_consent_at = ?,
                  email_verified_at = COALESCE(email_verified_at, ?), updated_at = ?
           WHERE id = ?""",
        account.passwordHash, account.displayName, account.language, account.healthConsentAt,
        account.emailVerifiedAt, now, account.id.value,
    )
}

fun JdbcTransaction.updatePasswordHash(id: AccountId, passwordHash: String, now: Instant) {
    update("UPDATE accounts SET password_hash = ?, updated_at = ? WHERE id = ?", passwordHash, now, id.value)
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
fun JdbcTransaction.isAdmin(id: AccountId): Boolean =
    queryOne("SELECT 1 FROM admins WHERE account_id = ?", id.value) { true } ?: false
