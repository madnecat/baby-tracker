package fr.candelaresi.serelina.app.trends

import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.day.CalendarDays
import fr.candelaresi.serelina.domain.day.NightRange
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * L'historique d'une personne pour les Tendances et le Journal (B-112), lu dans une transaction : la personne, le
 * fuseau et la plage de nuit du foyer, la date de sa première saisie, et ses saisies depuis un instant calculé sur
 * les jours du foyer. Ensuite, sans
 * base, [input] prépare ce que les graphiques lisent pour une suite de jours.
 */
internal class PersonHistory(
    val person: PersonRow,
    val days: CalendarDays,
    val nightRange: NightRange,
    val firstEntry: LocalDate?,
    val rows: List<EventRow>,
    private val medicationNames: Map<MedicationId, String>,
    val now: Instant,
) {
    val today: LocalDate get() = days.dateOf(now)

    /** Ce que lisent les graphiques sur les jours [period] (les saisies chargées doivent les couvrir). */
    fun input(period: List<CalendarDay>): TrendInput {
        val events = rows.map { it.event }
        val sleeps = sleepIntervals(events, now)
        return TrendInput(
            days = TrendDays(period, now, firstEntry),
            now = now,
            events = events,
            sleeps = sleeps,
            wakeWindows = sleeps.wakeWindows(events, person.birthDate, now, days.zone),
            nightRange = nightRange,
            medicationNames = medicationNames,
        )
    }

    companion object {
        /** Une saisie peut être datée jusqu'à 5 minutes dans le futur (api.md). */
        private val AHEAD: Duration = Duration.ofMinutes(5)

        /** [from] : depuis quand lire les saisies, d'après les jours du foyer (son fuseau) et la date d'aujourd'hui. */
        fun JdbcTransaction.loadHistory(household: HouseholdId, personId: PersonId, now: Instant, from: (CalendarDays, LocalDate) -> Instant): PersonHistory {
            val person = findPerson(household, personId) ?: throw notFound()
            val row = checkNotNull(findHousehold(household))
            val zone = ZoneId.of(row.timezone.value)
            val calendar = CalendarDays(zone)
            val rows = personEvents(household, personId, from(calendar, calendar.dateOf(now)), now.plus(AHEAD))
            val names = rows.mapNotNull { it.event.medicationId }.distinct()
                .mapNotNull { id -> findMedication(household, id)?.let { id to it.medication.name } }.toMap()
            return PersonHistory(
                person = person,
                days = calendar,
                nightRange = NightRange(row.nightStart, row.nightEnd, zone),
                firstEntry = firstEventStart(household, personId)?.atZone(zone)?.toLocalDate(),
                rows = rows,
                medicationNames = names,
                now = now,
            )
        }
    }
}
