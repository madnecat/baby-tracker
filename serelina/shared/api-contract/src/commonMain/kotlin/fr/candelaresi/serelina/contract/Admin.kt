package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// L'administration (B-114, docs/v1/api.md « Administration », écrans H10.17 à H10.19) : des chiffres et des
// identifiants. Jamais un prénom, ni une donnée de santé, ni la liste des adresses.

/** `GET /v1/admin/overview`. */
@Serializable
data class AdminOverviewResponse(
    val households: Int,
    /** Créés depuis le 1er du mois (UTC). */
    val householdsThisMonth: Int,
    /** Avec une saisie ou un membre qui a utilisé l'app depuis 7 jours. */
    val householdsActiveLast7Days: Int,
    /** Comptes à l'adresse confirmée, aidants compris. */
    val accounts: Int,
    val caregivers: Int,
    val databaseBytes: Long,
)

/** `GET /v1/admin/households` : une ligne par foyer, l'activité la plus récente d'abord. */
@Serializable
data class AdminHouseholdsResponse(val households: List<AdminHousehold>)

@Serializable
data class AdminHousehold(
    val id: String,
    val members: Int,
    /** Nés ou à venir. */
    val children: Int,
    val entryCount: Long,
    val createdAt: String,
    val lastActivityAt: String,
)

/** `POST /v1/admin/accounts/search` : l'adresse exacte, dans le corps (jamais dans l'adresse de la page). */
@Serializable
data class SearchAccountRequest(val email: String = "")

/** Le compte trouvé. */
@Serializable
data class AdminAccountResponse(
    val id: String,
    /** Absent tant que l'adresse n'est pas confirmée. */
    val household: AdminAccountHousehold? = null,
    val createdAt: String,
    /** Le dernier usage de l'app ; absent sans session ouverte (déconnecté partout, ou bloqué). */
    val lastUsedAt: String? = null,
    /** `active`, `unverified` (adresse pas confirmée) ou `blocked`. */
    val status: String,
    /** Un compte administrateur ne se bloque ni ne se supprime ici. */
    val isAdmin: Boolean,
)

@Serializable
data class AdminAccountHousehold(
    val id: String,
    val role: String,
    /** Le seul parent : supprimer ce compte supprime aussi le foyer et ses données. */
    val lastParent: Boolean,
)

/** `POST /v1/admin/accounts/{accountId}/block` et `…/delete`. Répond `204`. */
@Serializable
data class AdminAccountActionRequest(
    /** Le mot de passe de l'administrateur connecté. */
    val adminPassword: String = "",
    /** `abus`, `demande_rgpd` ou `autre`. */
    val reason: String = "",
)

/** `POST /v1/admin/accounts/{accountId}/unblock` : sans motif. Répond `204`. */
@Serializable
data class UnblockAccountRequest(val adminPassword: String = "")

/** `GET /v1/admin/actions` : le journal, la plus récente d'abord (200 au plus). */
@Serializable
data class AdminActionsResponse(val actions: List<AdminAction>)

@Serializable
data class AdminAction(
    /** `block`, `unblock` ou `delete`. */
    val action: String,
    val targetAccountId: String,
    /** Absent pour un déblocage. */
    val reason: String? = null,
    val createdAt: String,
)

/** `GET /v1/admin/server` : lecture seule. */
@Serializable
data class AdminServerResponse(
    val version: String,
    /** La dernière sauvegarde, réussie ou non ; absente s'il n'y en a pas encore. */
    val lastBackup: AdminBackup? = null,
    /** La dernière réussie : la même, si tout va bien. */
    val lastSuccessfulBackup: AdminBackup? = null,
    val unverifiedAccounts: Int,
    /** Parmi eux, ceux dont le lien a expiré : effacés au prochain passage. */
    val unverifiedAccountsExpired: Int,
)

@Serializable
data class AdminBackup(
    /** `nightly` ou `pre_migration`. */
    val kind: String,
    /** `ok` ou `failed`. */
    val status: String,
    val finishedAt: String,
    /** La taille de toutes les sauvegardes gardées ; absente après un échec. */
    val sizeBytes: Long? = null,
    /** L'espace libre du disque du serveur à ce moment-là. */
    val diskFreePercent: Int? = null,
)
