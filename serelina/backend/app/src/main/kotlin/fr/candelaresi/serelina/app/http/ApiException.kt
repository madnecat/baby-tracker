package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.contract.ErrorCode

/**
 * Erreur prévue, renvoyée au client avec son code stable. [message] est en anglais, pour un
 * développeur ; il ne contient jamais de donnée reçue (il pourrait finir dans une capture d'écran).
 */
class ApiException(
    val code: ErrorCode,
    override val message: String,
    val field: String? = null,
) : RuntimeException(message)
