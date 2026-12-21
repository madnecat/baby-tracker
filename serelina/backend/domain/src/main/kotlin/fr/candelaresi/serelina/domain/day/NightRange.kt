package fr.candelaresi.serelina.domain.day

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Une nuit : de [from] à [to], qui appartient à la date du matin où elle finit ([morning], api.md). */
data class Night(val from: Instant, val to: Instant, val morning: LocalDate)

/**
 * La plage de nuit du foyer (« 19:00 → 07:00 », heures locales de son fuseau ; `households.night_start` et
 * `night_end`, réglables par le foyer : [NightHours]). Elle donne le mode nuit d'Aujourd'hui (H1.5), le résumé du matin (H1.1),
 * l'ordre automatique des cartes et le graphique « Nuit et siestes ». Une plage qui ne passe pas minuit
 * (00:00 → 06:00) marche aussi. Une heure qui n'existe pas (passage à l'heure d'été) glisse à la suivante.
 */
class NightRange(val start: LocalTime, val end: LocalTime, val zone: ZoneId) {
    private val crossesMidnight: Boolean get() = start > end

    /** [at] tombe-t-il dans la plage ? */
    fun isNight(at: Instant): Boolean {
        val time = at.atZone(zone).toLocalTime()
        return if (crossesMidnight) time >= start || time < end else time >= start && time < end
    }

    /** La nuit qui finit le matin du jour [morning]. */
    fun nightEndingOn(morning: LocalDate): Night {
        val to = at(morning, end)
        val from = at(if (crossesMidnight) morning.minusDays(1) else morning, start)
        return Night(from, to, morning)
    }

    /** La dernière nuit finie à [now] (finie exactement à [now] compris). */
    fun lastEnded(now: Instant): Night {
        val today = now.atZone(zone).toLocalDate()
        val tonight = nightEndingOn(today)
        return if (tonight.to <= now) tonight else nightEndingOn(today.minusDays(1))
    }

    /** La nuit en cours à [now], ou `null` hors de la plage. */
    fun current(now: Instant): Night? {
        if (!isNight(now)) return null
        val today = now.atZone(zone).toLocalDate()
        return listOf(nightEndingOn(today), nightEndingOn(today.plusDays(1))).firstOrNull { now >= it.from && now < it.to }
    }

    /** Le matin : hors de la plage, depuis moins de [MORNING] après sa fin (le résumé de la nuit s'affiche, H1.1). */
    fun isMorning(now: Instant): Boolean = !isNight(now) && Duration.between(lastEnded(now).to, now) < MORNING

    private fun at(date: LocalDate, time: LocalTime): Instant = ZonedDateTime.of(date, time, zone).toInstant()

    companion object {
        /** Combien de temps après la fin de la nuit son résumé reste en tête d'Aujourd'hui. */
        val MORNING: Duration = Duration.ofHours(5)
    }
}
