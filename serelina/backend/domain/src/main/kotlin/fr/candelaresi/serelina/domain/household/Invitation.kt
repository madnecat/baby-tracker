package fr.candelaresi.serelina.domain.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.InvitationId
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaDuration

/**
 * Une invitation à rejoindre un foyer (B-105 ; docs/v1/api.md, « Foyer, membres, invitations ») :
 * par lien ou QR code, **7 jours**, **usage unique**, **annulable**, et le rôle est annoncé avant la
 * création du compte (H7.8). Le lien lui-même n'est jamais stocké, seulement son hachage (en base).
 *
 * L'usage unique est garanti par la base (une seule requête qui ne réussit que si l'invitation est
 * encore en attente) ; [isPending] sert à l'affichage et aux contrôles qui précèdent.
 */
data class Invitation(
    val id: InvitationId,
    val householdId: HouseholdId,
    val role: Role,
    val createdAt: Instant,
    val expiresAt: Instant,
    val usedAt: Instant?,
    val revokedAt: Instant?,
) {
    /** Ni utilisée, ni annulée, ni expirée : elle s'affiche dans Foyer (H5.1) et peut encore servir. */
    fun isPending(now: Instant): Boolean = usedAt == null && revokedAt == null && now.isBefore(expiresAt)

    /**
     * Ce qui empêche un compte de l'accepter, ou `null` s'il le peut (api.md, `POST /invitations/accept`).
     * Un compte n'a qu'un foyer en v1.0 : [current] est le sien (s'il en a un), [currentUsage] ce qu'il contient.
     * Il le quitte seulement s'il est vide (il sera alors supprimé).
     */
    fun joinRefusal(current: HouseholdId?, currentUsage: HouseholdUsage?): JoinRefusal? = when {
        current == householdId -> JoinRefusal.ALREADY_MEMBER
        current != null && currentUsage?.isEmpty != true -> JoinRefusal.CURRENT_HOUSEHOLD_NOT_EMPTY
        else -> null
    }

    companion object {
        val VALIDITY: Duration = 7.days

        /** Une nouvelle invitation, valable [VALIDITY] à partir de [now]. */
        fun create(householdId: HouseholdId, role: Role, now: Instant) = Invitation(
            id = InvitationId.random(),
            householdId = householdId,
            role = role,
            createdAt = now,
            expiresAt = now.plus(VALIDITY.toJavaDuration()),
            usedAt = null,
            revokedAt = null,
        )
    }
}

/** Pourquoi un compte ne peut pas accepter une invitation (`ALREADY_MEMBER`, `ALREADY_IN_HOUSEHOLD`). */
enum class JoinRefusal { ALREADY_MEMBER, CURRENT_HOUSEHOLD_NOT_EMPTY }
