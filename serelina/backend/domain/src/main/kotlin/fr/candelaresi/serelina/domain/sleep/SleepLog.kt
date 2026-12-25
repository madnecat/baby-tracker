package fr.candelaresi.serelina.domain.sleep

import fr.candelaresi.serelina.domain.day.Night
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import java.time.Duration
import java.time.Instant

/** Une pause plus courte (une couche, un rot) n'est pas un réveil dans la nuit (`minWakeMinutes` de la 0.20). */
private val MIN_WAKE: Duration = Duration.ofMinutes(10)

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

/**
 * Les sommeils d'une nuit, entre deux vrais réveils (règle de Thomas, 25 décembre 2026) :
 * - deux sommeils séparés de moins de [MIN_WAKE] n'en font qu'un, pause comprise : 3 h, 5 min d'éveil, 3 h donnent 6 h 05 ;
 * - un sommeil qui touche la nuit compte en entier, sans coupure aux bornes : pour une nuit de 19 h à 7 h, 18 h 45 à
 *   1 h donnent 6 h 15, et 5 h à 7 h 30 donnent 2 h 30 ;
 * - un sommeil commencé à la fin de la nuit ou après est une sieste.
 */
fun SleepIntervals.nightStretches(night: Night): List<Pair<Instant, Instant>> {
    val stretches = mutableListOf<Pair<Instant, Instant>>()
    for ((start, end) in kept()) {
        val last = stretches.lastOrNull()
        if (last != null && Duration.between(last.second, start) < MIN_WAKE) {
            stretches[stretches.lastIndex] = last.first to end
        } else {
            stretches += start to end
        }
    }
    return stretches.filter { (start, end) -> end > night.from && start < night.to }
}

/** Le plus long sommeil d'une nuit ([nightStretches]), en minutes, ou `null` sans sommeil. */
fun SleepIntervals.longestNightSleepMinutes(night: Night): Long? =
    nightStretches(night).maxOfOrNull { (start, end) -> Math.round(Duration.between(start, end).toMillis() / MINUTE_MS) }

/** Les éveils observés (graphique « Fenêtres d'éveil ») d'un enfant né le [birthDate], à [now]. */
fun SleepIntervals.wakeWindows(events: List<Event>, birthDate: java.time.LocalDate?, now: Instant, zone: java.time.ZoneId): List<WakeWindow> =
    WakeWindows.observed(intervals, sleepLog(events), SleepClock.ageInWeeks(birthDate, now.ms()), SleepClock(zone))

/** Les sommeils retenus (ni oubliés, ni suspects), du début à la fin (maintenant s'il tourne). */
fun SleepIntervals.kept(): List<Pair<Instant, Instant>> =
    intervals.filter { !it.suspect }.map { it.start.instant() to it.effectiveEnd.instant() }
