package fr.candelaresi.serelina.domain.day

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Un jour calendaire du fuseau du foyer : de minuit à minuit (23 h ou 25 h un jour de changement d'heure). */
data class CalendarDay(val date: LocalDate, val from: Instant, val to: Instant) {
    /** Le jour n'est pas fini à [now] (« aujourd'hui en cours », pointillé des Tendances). */
    fun isPartial(now: Instant): Boolean = to > now
}

/** Découper le temps en jours du fuseau du foyer (api.md, « Règles des vues découpées en jours »). */
class CalendarDays(val zone: ZoneId) {
    fun day(date: LocalDate): CalendarDay =
        CalendarDay(date, date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())

    /** Les jours de [first] à [last] compris. */
    fun range(first: LocalDate, last: LocalDate): List<CalendarDay> =
        generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.map(::day).toList()

    fun dateOf(at: Instant): LocalDate = at.atZone(zone).toLocalDate()
}
