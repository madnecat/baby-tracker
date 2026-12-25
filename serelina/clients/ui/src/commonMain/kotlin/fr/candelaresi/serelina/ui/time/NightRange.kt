package fr.candelaresi.serelina.ui.time

import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** La plage de nuit d'un foyer, dans son fuseau. Elle passe minuit, ou pas : un foyer peut vivre la nuit. */
internal data class NightRange(val start: LocalTime, val end: LocalTime, val timeZone: TimeZone) {
    operator fun contains(instant: Instant): Boolean {
        val time = instant.toLocalDateTime(timeZone).time
        return if (start < end) time >= start && time < end else time >= start || time < end
    }

    /** Pour la garder sur l'appareil. */
    fun save() = "$start $end ${timeZone.id}"

    companion object {
        /** `null` si [saved] est vide, ou écrit par une autre version de l'app. */
        fun restore(saved: String): NightRange? {
            val (start, end, timeZone) = saved.split(' ').takeIf { it.size == 3 } ?: return null
            return of(start, end, timeZone)
        }

        fun of(start: String, end: String, timeZone: String): NightRange? = runCatching {
            NightRange(LocalTime.parse(start), LocalTime.parse(end), timeZones.get(timeZone))
        }.getOrNull()
    }
}
