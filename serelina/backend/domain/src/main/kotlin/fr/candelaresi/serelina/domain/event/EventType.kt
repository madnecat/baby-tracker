package fr.candelaresi.serelina.domain.event

import fr.candelaresi.serelina.domain.person.Feature

/**
 * Les sortes de saisies (B-107 ; base-de-donnees.md, « Saisies »). [code] est la valeur de l'API et de la
 * base (`events.type`, contrainte CHECK de V002).
 *
 * - [feature] : la fonction à la carte qui doit être activée pour noter ce type (`FEATURE_DISABLED` sinon).
 * - [isTimer] : une saisie qui dure (minuteur possible : `endedAt` vide tant qu'il tourne). Les autres sont
 *   instantanées : la base garde `ended_at = started_at`.
 */
enum class EventType(val code: String, val feature: Feature, val isTimer: Boolean) {
    BREASTFEEDING("breastfeeding", Feature.BREASTFEEDING, isTimer = true),
    BOTTLE("bottle", Feature.BOTTLE, isTimer = false),
    DIAPER("diaper", Feature.DIAPERS, isTimer = false),
    SLEEP("sleep", Feature.SLEEP, isTimer = true),
    OUTING("outing", Feature.OUTINGS, isTimer = true),
    TUMMY_TIME("tummy_time", Feature.TUMMY_TIME, isTimer = true),
    MEDICATION("medication", Feature.MEDICATION_TEMPERATURE, isTimer = false),
    TEMPERATURE("temperature", Feature.MEDICATION_TEMPERATURE, isTimer = false),
    CONTRACTION("contraction", Feature.CONTRACTIONS, isTimer = true),
    ;

    companion object {
        /** Le type de ce texte, ou `null` s'il n'en est pas un. */
        fun parse(code: String): EventType? = entries.firstOrNull { it.code == code }

        /** Un type déjà en base, donc déjà vérifié (contrainte CHECK). */
        fun trusted(stored: String): EventType = requireNotNull(parse(stored)) { "unknown event type in database" }
    }
}
