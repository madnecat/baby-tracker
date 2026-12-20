package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.InvitationId
import fr.candelaresi.serelina.domain.household.Role
import java.util.UUID

// Lire ce que le client envoie aux routes du foyer (B-105) : les identifiants de l'adresse et le rôle
// demandé. Un identifiant mal formé répond `404` comme un identifiant inconnu ; un rôle inconnu, `400`.

/** Le foyer choisi par l'adresse, ou `null` si l'identifiant est absent ou mal formé. */
internal fun householdIdOf(raw: String?): HouseholdId? = raw?.let(::parseUuid)?.let(::HouseholdId)

/** Le membre visé par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun memberIdOf(raw: String?): AccountId = raw?.let(::parseUuid)?.let(::AccountId) ?: throw notFound()

/** L'invitation visée par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun invitationIdOf(raw: String?): InvitationId = raw?.let(::parseUuid)?.let(::InvitationId) ?: throw notFound()

/** Le rôle du corps de la requête ; `400 VALIDATION_FAILED` s'il n'est ni `parent` ni `caregiver`. */
internal fun requestedRole(raw: String): Role = Role.parse(raw) ?: invalid("role", "Role must be parent or caregiver")

/**
 * Un UUID écrit sous sa forme canonique (minuscules ou majuscules), ou `null`. Partagé avec les routes
 * des personnes (`app/person`, B-106) : un identifiant mal formé répond partout de la même façon.
 */
internal fun parseUuid(raw: String): UUID? =
    runCatching { UUID.fromString(raw) }.getOrNull()?.takeIf { it.toString() == raw.lowercase() }
