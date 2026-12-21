package fr.candelaresi.serelina.domain.day

import java.time.LocalTime

/**
 * Les deux heures de la plage de nuit telles que le foyer les règle (H6.4, B-113) : « 19:00 → 07:00 », deux
 * roues au pas de [STEP_MINUTES] minutes. Une plage de jour (08:00 → 16:00, travail de nuit) est permise. Seule
 * règle : le début et la fin diffèrent (sinon la nuit serait vide). Ce que la plage donne ensuite : [NightRange].
 */
data class NightHours(val start: LocalTime, val end: LocalTime) {
    /** Les heures après un changement (`null` : cette heure ne change pas), ou `null` si la nuit serait vide. */
    fun changedTo(start: LocalTime?, end: LocalTime?): NightHours? =
        NightHours(start ?: this.start, end ?: this.end).takeIf { it.start != it.end }

    companion object {
        const val STEP_MINUTES = 30
        private val FORMAT = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")

        /** Une heure `HH:MM` au pas de [STEP_MINUTES] minutes, ou `null`. */
        fun parse(raw: String): LocalTime? =
            raw.takeIf(FORMAT::matches)?.let(LocalTime::parse)?.takeIf { it.minute % STEP_MINUTES == 0 }
    }
}
