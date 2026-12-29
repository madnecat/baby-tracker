package fr.candelaresi.serelina.contract

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Les codes d'erreur sont stables : en v1, on n'ajoute que (api.md, « Adresse et versions »).
 * Renommer ou supprimer un code, ou changer son statut, fait échouer ce test. Pour ajouter un code :
 * l'ajouter à ErrorCode, à cette liste et au tableau « Codes d'erreur » de docs/v1/api.md.
 */
class ErrorCodeTest {
    private val expected = mapOf(
        "VALIDATION_FAILED" to 400,
        "UNAUTHENTICATED" to 401,
        "FORBIDDEN_ROLE" to 403,
        "NOT_FOUND" to 404,
        "INVALID_CREDENTIALS" to 401,
        "EMAIL_NOT_VERIFIED" to 403,
        "ACCOUNT_BLOCKED" to 403,
        "TOO_MANY_ATTEMPTS" to 429,
        "PASSWORD_TOO_SHORT" to 400,
        "CURRENT_PASSWORD_WRONG" to 400,
        "CONSENT_REQUIRED" to 400,
        "TOKEN_INVALID" to 410,
        "INVITATION_INVALID" to 410,
        "ALREADY_MEMBER" to 409,
        "ALREADY_IN_HOUSEHOLD" to 409,
        "LAST_PARENT" to 409,
        "FEATURE_DISABLED" to 409,
        "TIMER_LIMIT_REACHED" to 409,
        "TIMER_NOT_RUNNING" to 409,
        "EVENT_TIMES_INVALID" to 400,
        "EVENT_ID_CONFLICT" to 409,
        "FREEZER_REFERENCE_TAKEN" to 409,
        "FREEZER_BAG_NOT_FROZEN" to 409,
        "ADMIN_PASSWORD_WRONG" to 400,
        "CLIENT_HEADER_MISSING" to 403,
        "METHOD_NOT_ALLOWED" to 405,
        "INTERNAL_ERROR" to 500,
        "SERVICE_UNAVAILABLE" to 503,
        "ALREADY_BORN" to 409,
        "ORIGIN_NOT_ALLOWED" to 403,
        "MEDICATION_ALREADY_EXISTS" to 409,
        "FREEZER_UNDO_UNAVAILABLE" to 409,
        "ADMIN_ACCOUNT_PROTECTED" to 409,
        "REQUEST_TOO_LARGE" to 413,
    )

    @Test
    fun `la liste des codes et de leurs statuts ne change que par ajout`() {
        assertEquals(expected, ErrorCode.entries.associate { it.name to it.httpStatus })
    }
}
