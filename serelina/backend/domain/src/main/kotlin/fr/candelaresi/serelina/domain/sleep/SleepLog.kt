package fr.candelaresi.serelina.domain.sleep

import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import java.time.Instant

/** Les saisies d'une personne vues par l'estimation de sommeil (tous types : les autres attestent un éveil). */
fun sleepLog(events: List<Event>): List<SleepLogEntry> =
    events.map { SleepLogEntry(it.type == EventType.SLEEP, it.startedAt.ms(), it.endedAt?.ms()) }

/** Les sommeils nettoyés de ces saisies à [now] (fusion des chevauchements, minuteurs oubliés écartés). */
fun sleepIntervals(events: List<Event>, now: Instant): SleepIntervals = SleepIntervals.of(sleepLog(events), now.ms())

/** Minutes de sommeil entre deux instants, chaque sommeil coupé aux bornes. */
fun SleepIntervals.minutesBetween(from: Instant, to: Instant): Long = minutesIn(from.ms(), to.ms())

/** Les sommeils retenus (ni oubliés, ni suspects) qui touchent `[from, to)`, coupés aux bornes, en millisecondes. */
fun SleepIntervals.clippedBetween(from: Instant, to: Instant): List<Pair<Instant, Instant>> =
    intervals.filter { !it.suspect && it.start < to.ms() && it.effectiveEnd > from.ms() }
        .map { maxOf(it.start, from.ms()).instant() to minOf(it.effectiveEnd, to.ms()).instant() }

/** Les éveils observés (graphique « Fenêtres d'éveil ») d'un enfant né le [birthDate], à [now]. */
fun SleepIntervals.wakeWindows(events: List<Event>, birthDate: java.time.LocalDate?, now: Instant, zone: java.time.ZoneId): List<WakeWindow> =
    WakeWindows.observed(intervals, sleepLog(events), SleepClock.ageInWeeks(birthDate, now.ms()), SleepClock(zone))

/** Les sommeils retenus (ni oubliés, ni suspects), du début à la fin (maintenant s'il tourne). */
fun SleepIntervals.kept(): List<Pair<Instant, Instant>> =
    intervals.filter { !it.suspect }.map { it.start.instant() to it.effectiveEnd.instant() }
