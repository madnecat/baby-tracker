package fr.candelaresi.serelina.app.history

import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.day.CalendarDays
import fr.candelaresi.serelina.domain.day.NightRange
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.sleep.sleepIntervals
import fr.candelaresi.serelina.domain.sleep.wakeWindows
import fr.candelaresi.serelina.domain.trends.TrendDays
import fr.candelaresi.serelina.domain.trends.TrendInput
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.PersonRow
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.findMedication
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.firstEventStart
import fr.candelaresi.serelina.persistence.household.personEvents
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * L'historique d'une personne pour les Tendances et le Journal (B-112), lu dans une transaction : la personne, le
 * fuseau et la plage de nuit du foyer, la date de sa première saisie, et ses saisies depuis un instant calculé sur
 * les jours du foyer. Ensuite, sans base, [input] prépare ce que les graphiques lisent pour une suite de jours.
 */
internal class PersonHistory(
    val person: PersonRow,
    val days: CalendarDays,
    val nightRange: NightRange,
    val firstEntry: LocalDate?,
    val rows: List<EventRow>,
    /** Les fiches des prises chargées, même retirées. */
    val medications: List<Medication>,
    val now: Instant,
) {
    val today: LocalDate get() = days.dateOf(now)

    /** Les saisies chargées, sans leurs dates d'écriture. */
    val events: List<Event> = rows.map { it.event }

    /** Ce que lisent les graphiques sur les jours [period] (les saisies chargées doivent les couvrir). */
    fun input(period: List<CalendarDay>, withWakeWindows: Boolean = true): TrendInput {
        val sleeps = sleepIntervals(events, now)
        return TrendInput(
            days = TrendDays(period, now, firstEntry),
            now = now,
            events = events,
            sleeps = sleeps,
            wakeWindows = if (withWakeWindows) sleeps.wakeWindows(events, person.birthDate, now, days.zone) else emptyList(),
            nightRange = nightRange,
            medicationNames = medications.associate { it.id to it.name },
        )
    }

    companion object {
        /**
         * [window] : de quand à quand lire les saisies (la fin : `null` jusqu'à maintenant), d'après les jours et la
         * plage de nuit du foyer et la date d'aujourd'hui. Seules les saisies des fonctions activées sont gardées.
         */
        fun JdbcTransaction.loadHistory(
            household: HouseholdId,
            personId: PersonId,
            now: Instant,
            window: (CalendarDays, NightRange, LocalDate) -> Pair<Instant, Instant?>,
        ): PersonHistory {
            val person = findPerson(household, personId) ?: throw notFound()
            val row = checkNotNull(findHousehold(household))
            val zone = ZoneId.of(row.timezone.value)
            val calendar = CalendarDays(zone)
            val nightRange = NightRange(row.nightStart, row.nightEnd, zone)
            val (from, until) = window(calendar, nightRange, calendar.dateOf(now))
            val end = until?.plus(PERIOD_TAIL)?.let { minOf(it, now.plus(ENTRY_AHEAD)) } ?: now.plus(ENTRY_AHEAD)
            val rows = personEvents(household, personId, from, end).ofEnabled(person.features)
            val medications = rows.mapNotNull { it.event.medicationId }.distinct().mapNotNull { findMedication(household, it)?.medication }
            return PersonHistory(
                person = person,
                days = calendar,
                nightRange = nightRange,
                firstEntry = firstEventStart(household, personId)?.atZone(zone)?.toLocalDate(),
                rows = rows,
                medications = medications,
                now = now,
            )
        }
    }
}
