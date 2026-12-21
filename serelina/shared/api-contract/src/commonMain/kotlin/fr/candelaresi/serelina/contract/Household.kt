package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des appels « Foyer, membres, invitations » (B-105, docs/v1/api.md).
// Instants en ISO 8601 UTC ; rôles `parent` ou `caregiver`.

/** `GET /v1/households/{householdId}` (parents seulement) : l'écran Foyer (H5.1). */
@Serializable
data class HouseholdResponse(
    val id: String,
    /** Le fuseau du foyer (IANA). */
    val timezone: String,
    /** La plage de nuit, heures locales du foyer, `HH:MM` (« 19:00 → 07:00 »). */
    val nightStart: String,
    val nightEnd: String,
    /** Le congélateur du foyer est activé (B-110 ; interrupteur `PUT …/freezer/enabled`). */
    val freezerEnabled: Boolean,
    /** Toutes les personnes : enfants d'abord, puis les fiches adultes. Les fonctions à la carte viennent avec B-106. */
    val persons: List<MePerson>,
    /** Les membres, parents d'abord. */
    val members: List<HouseholdMember>,
    /** Les invitations encore en attente (ni utilisées, ni annulées, ni expirées), annulables. */
    val invitations: List<PendingInvitation>,
)

@Serializable
data class HouseholdMember(
    val accountId: String,
    val displayName: String,
    val role: String,
    val joinedAt: String,
    /** Le nombre de saisies faites par ce membre dans ce foyer (« 126 saisies », H5.5). */
    val entryCount: Int,
)

@Serializable
data class PendingInvitation(
    val id: String,
    val role: String,
    val createdAt: String,
    val expiresAt: String,
)

/** `PATCH /v1/households/{householdId}/members/{accountId}` : le nouveau rôle. Répond `204`. */
@Serializable
data class ChangeRoleRequest(
    val role: String = "",
)

/** `POST /v1/households/{householdId}/invitations` : le rôle d'abord (H5.2). */
@Serializable
data class CreateInvitationRequest(
    val role: String = "",
)

/**
 * La nouvelle invitation. [url] va dans le QR code ou se partage ; le jeton est après `#token=` et
 * ne se relit plus jamais : seul son hachage est gardé.
 */
@Serializable
data class CreateInvitationResponse(
    val id: String,
    val url: String,
    val role: String,
    val expiresAt: String,
)

/** `POST /v1/invitations/inspect` et `POST /v1/invitations/accept`. */
@Serializable
data class InvitationTokenRequest(
    /** Le jeton lu après `#token=` dans le lien. */
    val token: String = "",
)

/** Ce que montre « Invitation reçue » (H7.8) : « Thomas invite à rejoindre le foyer de Léa. Rôle : Aidant. » */
@Serializable
data class InvitationInspectResponse(
    /** Le prénom de qui invite ; absent si son compte a été supprimé depuis. */
    val inviterName: String? = null,
    /** Les prénoms des enfants du foyer, du plus ancien au plus récent (vide : « le foyer de Thomas »). */
    val childrenNames: List<String>,
    val role: String,
    /** « Lien valable 7 jours ». */
    val expiresAt: String,
)
