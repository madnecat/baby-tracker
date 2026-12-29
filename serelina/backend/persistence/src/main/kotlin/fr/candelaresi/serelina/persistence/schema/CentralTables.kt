package fr.candelaresi.serelina.persistence.schema

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

// Les tables du niveau central (migration V001, base-de-donnees.md « Niveau central ») : sans règle par
// ligne. Seules les colonnes que l'app lit ou écrit sont décrites.

object AccountsTable : Table("accounts") {
    val id = accountId("id")
    val email = text("email")
    val emailVerifiedAt = instant("email_verified_at").nullable()
    val passwordHash = text("password_hash")
    val displayName = text("display_name")
    val language = text("language")
    val units = text("units")
    val theme = text("theme").nullable()
    val healthConsentAt = instant("health_consent_at").nullable()
    /** V009 (P-30) : la version des textes acceptés ce jour-là. */
    val consentVersion = text("consent_version").nullable()
    val blockedAt = instant("blocked_at").nullable()
    /** V004 (B-105) : le hachage de l'invitation qui attend la confirmation de l'adresse. */
    val pendingInvitationHash = text("pending_invitation_hash").nullable()
    val createdAt = instant("created_at")
    val updatedAt = instant("updated_at")
    override val primaryKey = PrimaryKey(id)
}

object SessionsTable : Table("sessions") {
    val tokenHash = text("token_hash")
    val accountId = accountId("account_id")
    val createdAt = instant("created_at")
    val lastUsedAt = instant("last_used_at")
    val expiresAt = instant("expires_at")
    override val primaryKey = PrimaryKey(tokenHash)
}

object EmailTokensTable : Table("email_tokens") {
    val tokenHash = text("token_hash")
    val accountId = accountId("account_id")
    val purpose = text("purpose")
    val expiresAt = instant("expires_at")
    val usedAt = instant("used_at").nullable()
    val createdAt = instant("created_at")
    override val primaryKey = PrimaryKey(tokenHash)
}

object LoginAttemptsTable : Table("login_attempts") {
    val id = javaUUID("id")
    val key = text("key")
    val attemptedAt = instant("attempted_at")
    override val primaryKey = PrimaryKey(id)
}

object AdminsTable : Table("admins") {
    val accountId = accountId("account_id")
    override val primaryKey = PrimaryKey(accountId)
}

/** L'annonce de l'administration (B-114) : une ligne au plus. */
object AnnouncementsTable : Table("announcements") {
    val id = announcementId("id")
    val textByLanguage = jsonb("text_by_language")
    val activeFrom = instant("active_from")
    val activeUntil = instant("active_until").nullable()
    val createdAt = instant("created_at")
    override val primaryKey = PrimaryKey(id)
}

/** Le journal des actions de l'administration (B-114) : l'app y ajoute, sans modifier ni effacer (V001). */
object AdminActionsTable : Table("admin_actions") {
    val id = javaUUID("id")
    val adminAccountId = accountId("admin_account_id").nullable()
    val action = text("action")
    val targetAccountId = accountId("target_account_id")
    val reason = text("reason").nullable()
    val createdAt = instant("created_at")
    override val primaryKey = PrimaryKey(id)
}

/** L'état des sauvegardes, écrit par la sauvegarde seulement (B-116) ; l'app le lit (B-114). */
object BackupRunsTable : Table("backup_runs") {
    val id = javaUUID("id")
    val kind = text("kind")
    val finishedAt = instant("finished_at")
    val status = text("status")
    val sizeBytes = long("size_bytes").nullable()
    val diskFreePercent = short("disk_free_percent").nullable()
    override val primaryKey = PrimaryKey(id)
}
