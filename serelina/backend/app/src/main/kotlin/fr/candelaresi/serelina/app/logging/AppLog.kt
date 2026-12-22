package fr.candelaresi.serelina.app.logging

import net.logstash.logback.argument.StructuredArguments
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * Les codes `event` des logs (docs/v1/logs.md, « Ce qu'on journalise »). Stables : on filtre dessus.
 * Les cartes suivantes ajoutent les leurs (`auth.*`, `household.*`, `admin.*`…).
 */
enum class LogEvent(val code: String) {
    HTTP_REQUEST("http.request"),
    HTTP_ERROR("http.error"),
    APP_STARTED("app.started"),
    APP_STOPPING("app.stopping"),
    APP_STOPPED("app.stopped"),
    APP_CONFIG_INVALID("app.config.invalid"),
    DB_MIGRATION_STARTED("db.migration.started"),
    DB_MIGRATION_SUCCEEDED("db.migration.succeeded"),
    DB_MIGRATION_FAILED("db.migration.failed"),
    /** Un e-mail accepté par le serveur SMTP (B-115). */
    MAIL_SENT("mail.sent"),
    /** Un e-mail que le serveur SMTP n'a pas pris : en ERROR, il faut regarder (logs.md). */
    MAIL_FAILED("mail.failed"),

    // B-103 (comptes et connexion par e-mail). Toujours avec `accountId` quand le compte est connu.
    /** Connexion réussie. */
    AUTH_LOGIN_SUCCEEDED("auth.login.succeeded"),
    /** Connexion refusée, avec sa raison : `bad_password`, `unknown_account`, `unverified`, `blocked`, `too_many_attempts`. */
    AUTH_LOGIN_FAILED("auth.login.failed"),
    AUTH_LOGOUT("auth.logout"),
    /** « Me déconnecter de mes autres appareils », avec le nombre de sessions fermées. */
    AUTH_LOGOUT_OTHERS("auth.logout.others"),
    AUTH_PASSWORD_CHANGED("auth.password.changed"),
    /** Nouveau mot de passe par le lien « Mot de passe oublié » (B-104), avec le nombre de sessions fermées. */
    AUTH_PASSWORD_RESET("auth.password.reset"),
    /** Inscription d'une nouvelle adresse (compte pas encore confirmé). */
    ACCOUNT_CREATED("account.created"),
    /** Adresse confirmée par le lien de l'e-mail. */
    ACCOUNT_VERIFIED("account.verified"),
    /** Compte supprimé par son titulaire (B-113). */
    ACCOUNT_DELETED("account.deleted"),

    // B-105 (foyers, membres, rôles, invitations). Avec `householdId` : ce sont des événements de sécurité (logs.md).
    /** Accès refusé à un foyer (pas membre : 404 ; aidant sur une route de parent : 403), en WARN. */
    AUTHZ_DENIED("authz.denied"),
    HOUSEHOLD_INVITATION_CREATED("household.invitation.created"),
    HOUSEHOLD_INVITATION_REVOKED("household.invitation.revoked"),
    /** Un compte rejoint un foyer par une invitation (acceptée, ou à la confirmation de l'adresse). */
    HOUSEHOLD_JOINED("household.joined"),
    HOUSEHOLD_MEMBER_ROLE_CHANGED("household.member.role_changed"),
    HOUSEHOLD_MEMBER_REMOVED("household.member.removed"),

    // B-106 (enfants et fonctions). Avec `householdId` : effacer un enfant efface toutes ses saisies, c'est un
    // geste à retrouver dans les logs. Jamais le prénom, ni les dates.
    HOUSEHOLD_CHILD_DELETED("household.child.deleted"),

    // B-113 (réglages). Avec `householdId` : un foyer entier effacé (compte du dernier parent supprimé), ou sorti
    // dans un fichier. Des gestes à retrouver ; jamais le contenu.
    HOUSEHOLD_DELETED("household.deleted"),
    HOUSEHOLD_EXPORTED("household.exported"),

    // B-114 (administration). `accountId` : l'administrateur ; `targetAccountId` : le compte visé ; `reason` : le motif
    // (liste fermée). Jamais l'adresse du compte ni le texte de l'annonce.
    ADMIN_ACCOUNT_BLOCKED("admin.account.blocked"),
    ADMIN_ACCOUNT_UNBLOCKED("admin.account.unblocked"),
    ADMIN_ACCOUNT_DELETED("admin.account.deleted"),
    ADMIN_ANNOUNCEMENT_PUBLISHED("admin.announcement.published"),
    ADMIN_ANNOUNCEMENT_WITHDRAWN("admin.announcement.withdrawn"),

    // B-107 (temps réel). L'écoute des avis de PostgreSQL est tombée ; elle recommence seule (ERROR, avec la trace).
    LIVE_LISTENER_FAILED("live.listener.failed"),

    // B-107 (temps réel). La revérification des droits d'une connexion a échoué (base injoignable) ; l'app est
    // débranchée en `1013` et se reconnecte (ERROR, avec la trace).
    LIVE_RECHECK_FAILED("live.recheck.failed"),
}

/**
 * Les seuls champs qu'une ligne de log peut porter, en plus de `correlationId`, `accountId` et
 * `version` (posés automatiquement). Liste fermée : rien de personnel ne peut y entrer par erreur
 * (logs.md, « Ce qu'on ne journalise jamais »).
 */
enum class LogField(val key: String) {
    METHOD("method"),
    ROUTE("route"),
    STATUS("status"),
    DURATION_MS("durationMs"),
    ERROR_CODE("errorCode"),
    HTTP_PORT("httpPort"),
    HEALTH_PORT("healthPort"),
    REASON("reason"),
    /** Version du schéma avant et après une migration (`db.migration.*`), ex. « 3 ». */
    SCHEMA_FROM("schemaFrom"),
    SCHEMA_TO("schemaTo"),
    /** Nombre de migrations jouées. */
    MIGRATIONS_APPLIED("migrationsApplied"),
    /** Le modèle d'un e-mail (`mail.*`) : `verify` ou `reset`. Jamais l'adresse. */
    TEMPLATE("template"),
    /** La langue d'un e-mail (`mail.*`) : `fr` ou `en`. */
    LANGUAGE("language"),
    /** Nombre de sessions fermées (`auth.logout.others`, `auth.password.changed`). */
    SESSIONS_ENDED("sessionsEnded"),
    /** L'UUID d'un foyer : seulement sur `authz.denied` et `household.*` (logs.md). */
    HOUSEHOLD_ID("householdId"),
    /** L'UUID du compte visé par un changement de membre (`household.member.*`) ou par l'administration (`admin.account.*`). */
    TARGET_ACCOUNT_ID("targetAccountId"),
    /** Un rôle : `parent` ou `caregiver`. */
    ROLE("role"),
    /** Seulement sur les lignes `app.*` : pendant une requête, `version` vient déjà du contexte. */
    VERSION("version"),
}

/**
 * La seule façon d'écrire un log dans l'app : un code `event` et des champs de la liste fermée.
 * Le message de la ligne est le code de l'événement, jamais un texte libre.
 */
object AppLog {
    private val logger: Logger = LoggerFactory.getLogger("serelina")

    fun info(event: LogEvent, vararg fields: Pair<LogField, Any?>) {
        if (logger.isInfoEnabled) logger.info(event.code, *arguments(fields))
    }

    fun warn(event: LogEvent, vararg fields: Pair<LogField, Any?>) {
        if (logger.isWarnEnabled) logger.warn(event.code, *arguments(fields))
    }

    /** [error] n'est écrit qu'avec ses classes et ses lignes de code (SafeThrowableConverter), jamais son message. */
    fun error(event: LogEvent, error: Throwable?, vararg fields: Pair<LogField, Any?>) {
        if (logger.isErrorEnabled) logger.error(event.code, *arguments(fields), error)
    }

    private fun arguments(fields: Array<out Pair<LogField, Any?>>): Array<Any> =
        fields.filter { it.second != null }
            .map { (field, value) -> StructuredArguments.keyValue(field.key, value) }
            .toTypedArray()
}

/**
 * Écrit les lignes de [block] avec le champ `accountId` (logs.md : l'UUID du compte, sur chaque ligne
 * où il est connu). Jamais l'adresse e-mail.
 */
inline fun <T> withAccount(accountId: fr.candelaresi.serelina.domain.AccountId, block: () -> T): T =
    org.slf4j.MDC.putCloseable(ACCOUNT_ID_MDC, accountId.toString()).use { block() }

/** La clé du champ `accountId` dans les logs. */
const val ACCOUNT_ID_MDC = "accountId"
