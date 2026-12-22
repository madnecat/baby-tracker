package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// L'annonce de l'administration (B-114, docs/v1/api.md « Annonce », écran H10.18).

/** `GET /v1/announcement?language=fr` : `announcement` absente s'il n'y en a pas en ce moment. */
@Serializable
data class AnnouncementResponse(val announcement: PublicAnnouncement? = null)

@Serializable
data class PublicAnnouncement(
    /** Change à chaque publication : l'app retient celle qu'on a fermée. */
    val id: String,
    /** Dans la langue demandée, ou dans l'autre s'il manque. Du texte simple, jamais du HTML. */
    val text: String,
    /** Absente : jusqu'à nouvel ordre. */
    val endsAt: String? = null,
)

/** `PUT /v1/admin/announcement` : remplace l'annonce. */
@Serializable
data class PublishAnnouncementRequest(
    /** Un texte par langue (`fr`, `en`), au moins un, 500 caractères au plus. */
    val text: Map<String, String> = emptyMap(),
    /** Absente : tout de suite. */
    val startsAt: String? = null,
    /** Absente : jusqu'à ce qu'elle soit retirée. */
    val endsAt: String? = null,
)

/** `GET` et `PUT /v1/admin/announcement` : l'annonce publiée, même pas encore commencée ou déjà terminée. */
@Serializable
data class AdminAnnouncementResponse(val announcement: AdminAnnouncement? = null)

@Serializable
data class AdminAnnouncement(
    val id: String,
    val text: Map<String, String>,
    val startsAt: String,
    val endsAt: String? = null,
    /** Visible en ce moment dans l'app. */
    val visible: Boolean,
)
