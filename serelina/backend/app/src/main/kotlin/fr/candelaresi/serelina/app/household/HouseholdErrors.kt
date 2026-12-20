package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode

// Les erreurs des routes du foyer (B-105 ; docs/v1/api.md, « Codes d'erreur »).

/** Un foyer dont on n'est pas membre, un membre ou une invitation qui n'existe pas : `404`, jamais `403`. */
internal fun notFound() = ApiException(ErrorCode.NOT_FOUND, "Not found")

internal fun forbiddenRole() = ApiException(ErrorCode.FORBIDDEN_ROLE, "Only parents can do this")

internal fun lastParent() = ApiException(ErrorCode.LAST_PARENT, "The household must keep at least one parent")

internal fun invitationInvalid() = ApiException(ErrorCode.INVITATION_INVALID, "Invitation is unknown, expired, used or cancelled")

internal fun alreadyMember() = ApiException(ErrorCode.ALREADY_MEMBER, "Already a member of this household")

internal fun alreadyInHousehold() =
    ApiException(ErrorCode.ALREADY_IN_HOUSEHOLD, "Your household is not empty; an account has one household in v1.0")
