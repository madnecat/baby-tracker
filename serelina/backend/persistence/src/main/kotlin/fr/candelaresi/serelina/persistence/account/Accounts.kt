package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.account.ProfileChanges
import fr.candelaresi.serelina.persistence.schema.AccountsTable
import fr.candelaresi.serelina.persistence.schema.AdminsTable
import fr.candelaresi.serelina.persistence.schema.EmailTokensTable
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.core.wrap
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Le dépôt des comptes : la table `accounts` (niveau central, sans règle par ligne : base-de-donnees.md).
// Il charge et enregistre l'objet métier `Account` (backend/domain) ; les règles sont dans l'objet.
// À appeler dans `Database.central { … }`. Requêtes en DSL Exposed (tables dans `schema/`).

private fun ResultRow.toAccount() = Account(
    id = this[AccountsTable.id],
    email = EmailAddress.trusted(this[AccountsTable.email]),
    emailVerifiedAt = this[AccountsTable.emailVerifiedAt],
    passwordHash = this[AccountsTable.passwordHash],
    displayName = this[AccountsTable.displayName],
    language = this[AccountsTable.language],
    units = this[AccountsTable.units],
    theme = this[AccountsTable.theme],
    healthConsentAt = this[AccountsTable.healthConsentAt],
    consentVersion = this[AccountsTable.consentVersion],
    blockedAt = this[AccountsTable.blockedAt],
)

/** Le compte de cette adresse, sans tenir compte des majuscules (index `accounts_email_key`, sur `lower(email)`). */
fun JdbcTransaction.findAccountByEmail(email: EmailAddress): Account? = byEmail(email).singleOrNull()?.toAccount()

fun JdbcTransaction.findAccount(id: AccountId): Account? = byId(id).singleOrNull()?.toAccount()

/**
 * Le compte, verrouillé jusqu'à la fin de la transaction : à utiliser quand on décide d'après ce qu'on lit, puis qu'on
 * écrit. Une confirmation ou un changement de mot de passe en cours est attendu, et on lit son résultat.
 */
fun JdbcTransaction.lockAccount(id: AccountId): Account? =
    byId(id).forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate).singleOrNull()?.toAccount()

/** Comme [lockAccount], par l'adresse. */
fun JdbcTransaction.lockAccountByEmail(email: EmailAddress): Account? =
    byEmail(email).forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate).singleOrNull()?.toAccount()

private fun byId(id: AccountId) = AccountsTable.selectAll().where { AccountsTable.id eq id }

private fun byEmail(email: EmailAddress) =
    AccountsTable.selectAll().where { AccountsTable.email.lowerCase() eq stringParam(email.value).lowerCase() }

/** Un nouveau compte (`Account.signup`). Unités et thème prennent la valeur par défaut de la base. */
fun JdbcTransaction.insertAccount(account: Account, now: Instant) {
    AccountsTable.insert {
        it[id] = account.id
        it[email] = account.email.value
        it[emailVerifiedAt] = account.emailVerifiedAt
        it[passwordHash] = account.passwordHash
        it[displayName] = account.displayName
        it[language] = account.language
        it[healthConsentAt] = account.healthConsentAt
        it[consentVersion] = account.consentVersion
        it[createdAt] = now
        it[updatedAt] = now
    }
}

/**
 * Enregistre ce que l'inscription et la confirmation changent : prénom, mot de passe, langue,
 * consentement, confirmation. L'adresse, le blocage et les réglages ne bougent pas ici.
 * `email_verified_at` ne revient jamais à vide (`COALESCE` : la date déjà en base l'emporte).
 */
fun JdbcTransaction.saveAccount(account: Account, now: Instant) {
    AccountsTable.update({ AccountsTable.id eq account.id }) {
        it[passwordHash] = account.passwordHash
        it[displayName] = account.displayName
        it[language] = account.language
        it[healthConsentAt] = account.healthConsentAt
        it[consentVersion] = account.consentVersion
        val verified = AccountsTable.emailVerifiedAt
        it[verified] = Coalesce<Instant?, Instant?>(verified, verified.wrap(account.emailVerifiedAt))
        it[updatedAt] = now
    }
}

/** Les Réglages (B-113) : seules les colonnes des champs envoyés changent, deux réglages en même temps ne s'effacent pas. */
fun JdbcTransaction.updateProfile(id: AccountId, changes: ProfileChanges, now: Instant) {
    if (changes.isEmpty) return
    AccountsTable.update({ AccountsTable.id eq id }) { row ->
        changes.displayName?.let { row[displayName] = it }
        changes.language?.let { row[language] = it }
        changes.units?.let { row[units] = it }
        changes.theme?.let { row[theme] = it.stored }
        row[updatedAt] = now
    }
}

/**
 * Supprime le compte, définitivement (B-113). Les clés étrangères emportent ses sessions, liens, préférences et
 * adhésion, et ses fiches adultes avec leurs données de santé dans tous les foyers (V007) ; ses saisies pour les
 * autres gardent leur ligne, sans auteur (`entered_by` vide). Le foyer se règle avant, dans la même transaction.
 * Faux si le compte n'existe déjà plus.
 */
fun JdbcTransaction.deleteAccount(id: AccountId): Boolean = AccountsTable.deleteWhere { AccountsTable.id eq id } > 0

fun JdbcTransaction.updatePasswordHash(id: AccountId, passwordHash: String, now: Instant) {
    AccountsTable.update({ AccountsTable.id eq id }) {
        it[AccountsTable.passwordHash] = passwordHash
        it[updatedAt] = now
    }
}

/**
 * Supprime les comptes jamais confirmés dont aucun lien de confirmation n'est encore valable
 * (api.md : « supprimé quand son lien expire, au prochain passage du serveur », sans tâche planifiée).
 * Ils n'ont ni foyer ni donnée : le foyer n'est créé qu'à la confirmation. Au plus [limit] à la fois
 * (PostgreSQL n'a pas de `DELETE … LIMIT` : la limite est dans la sous-requête).
 */
fun JdbcTransaction.deleteAbandonedAccounts(now: Instant, limit: Int = 100): Int {
    val abandoned = AccountsTable.select(AccountsTable.id).where { isAbandoned(now) }.limit(limit)
    return AccountsTable.deleteWhere { AccountsTable.id inSubQuery abandoned }
}

/** Jamais confirmé, et plus aucun lien de confirmation valable. Un compte bloqué reste : l'effacer lèverait le blocage. */
private fun isAbandoned(now: Instant): Op<Boolean> {
    val validVerifyLink = EmailTokensTable.select(EmailTokensTable.tokenHash).where {
        (EmailTokensTable.accountId eq AccountsTable.id) and
            (EmailTokensTable.purpose eq EmailTokenPurpose.VERIFY_EMAIL.code) and
            EmailTokensTable.usedAt.isNull() and
            (EmailTokensTable.expiresAt greater now)
    }
    return AccountsTable.emailVerifiedAt.isNull() and AccountsTable.blockedAt.isNull() and notExists(validVerifyLink)
}

/** Combien de comptes (B-114) : confirmés, pas encore confirmés, et parmi ceux-ci ceux dont le lien a expiré. */
data class AccountCounts(val verified: Int, val unverified: Int, val unverifiedExpired: Int)

fun JdbcTransaction.countAccounts(now: Instant): AccountCounts = AccountCounts(
    verified = AccountsTable.selectAll().where { AccountsTable.emailVerifiedAt.isNotNull() }.count().toInt(),
    unverified = AccountsTable.selectAll().where { AccountsTable.emailVerifiedAt.isNull() }.count().toInt(),
    unverifiedExpired = AccountsTable.selectAll().where { isAbandoned(now) }.count().toInt(),
)

/** Bloque le compte (B-114). Faux s'il l'est déjà (ou n'existe plus). */
fun JdbcTransaction.blockAccount(id: AccountId, now: Instant): Boolean =
    AccountsTable.update({ (AccountsTable.id eq id) and AccountsTable.blockedAt.isNull() }) {
        it[blockedAt] = now
        it[updatedAt] = now
    } > 0

/** Débloque le compte (B-114). Faux s'il n'est pas bloqué (ou n'existe plus). */
fun JdbcTransaction.unblockAccount(id: AccountId, now: Instant): Boolean =
    AccountsTable.update({ (AccountsTable.id eq id) and AccountsTable.blockedAt.isNotNull() }) {
        it[blockedAt] = null
        it[updatedAt] = now
    } > 0

/** Quand le compte a été créé. */
fun JdbcTransaction.accountCreatedAt(id: AccountId): Instant? =
    AccountsTable.select(AccountsTable.createdAt).where { AccountsTable.id eq id }.singleOrNull()?.get(AccountsTable.createdAt)

/** Vrai si le compte est dans la table `admins` (remplie à la main sur le serveur). */
fun JdbcTransaction.isAdmin(id: AccountId): Boolean =
    !AdminsTable.selectAll().where { AdminsTable.accountId eq id }.empty()
