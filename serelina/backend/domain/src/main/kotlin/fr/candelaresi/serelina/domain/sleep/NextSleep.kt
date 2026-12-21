package fr.candelaresi.serelina.domain.sleep

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * L'estimation du prochain sommeil (`predictNextSleep` de la 0.20), portée sur le serveur **sans refonte**
 * (B-112 ; décision de Thomas du 2026-12-09 : même imparfaite, la refonte est un chantier à part). Quatre états :
 * éveillé (la fenêtre probable du prochain sommeil), endormi (le réveil probable), en retard (passé la fenêtre
 * habituelle : jamais de compte à rebours négatif) et inconnu (pas assez de données, minuteur oublié, rien noté
 * depuis un jour). Une **estimation**, toujours présentée comme telle (design/decisions.md).
 */
data class NextSleep(
    val state: State,
    val kind: Kind?,
    val from: Instant?,
    val to: Instant?,
    val point: Instant?,
    /** Minutes d'éveil (éveillé) ou de sommeil (endormi) estimées. */
    val minutes: Double?,
    /** Endormi plus longtemps que d'habitude. */
    val pastTypical: Boolean,
    val confidence: Confidence,
    val lastWakeAt: Instant?,
    val asleepSince: Instant?,
    val staleHistory: Boolean,
    val suspectRunningSleep: Boolean,
    val phase: SleepPhase,
    val lowQuality: Boolean,
    /** L'estimation vient des données de l'enfant (au moins 3 observations), sinon du repère d'âge. */
    val personal: Boolean,
    val samples: Int,
    val slot: DaySlot?,
    val adjustments: List<String>,
    val flags: List<String>,
) {
    enum class State(val code: String) { AWAKE("awake"), ASLEEP("asleep"), OVERDUE("overdue"), UNKNOWN("unknown") }

    enum class Kind(val code: String) { SLEEP("sleep"), NAP("nap"), NIGHT("night") }

    enum class Confidence(val code: String) { LOW("low"), MEDIUM("medium"), HIGH("high") }

    companion object {
        /** Une journée sans rien de noté : la saisie s'est arrêtée, on ne devine plus. */
        private const val STALE_HISTORY_MS = DAY_MS

        /**
         * L'estimation à [now] pour un enfant né le [dateOfBirth] (`null` : inconnue), à partir de toutes ses
         * saisies [entries] (les sommeils, et les autres pour reconnaître un sommeil oublié). [zone] : le fuseau du foyer.
         */
        fun estimate(entries: List<SleepLogEntry>, dateOfBirth: LocalDate?, now: Instant, zone: ZoneId): NextSleep {
            val clock = SleepClock(zone)
            val t = now.ms()
            val sleeps = SleepIntervals.of(entries, t)
            val ageWeeks = SleepClock.ageInWeeks(dateOfBirth, t)
            val windows = WakeWindows.observed(sleeps.intervals, entries, ageWeeks, clock)
            val phase = SleepPhases.detect(sleeps.intervals, windows, dateOfBirth, t, clock)
            val context = Context(t, clock, dateOfBirth, ageWeeks, sleeps, windows, phase, WakeWindows.quality(windows, t))
            return NextSleepRules(context).predict()
        }
    }
}

/** Tout ce que les règles lisent, calculé une fois. */
internal data class Context(
    val now: Double,
    val clock: SleepClock,
    val dateOfBirth: LocalDate?,
    val ageWeeks: Int?,
    val sleeps: SleepIntervals,
    val windows: List<WakeWindow>,
    val phase: SleepPhase,
    val quality: DataQuality,
) {
    val baseline = SleepGuidance.wakeWindowBaseline(ageWeeks ?: 0)
    val closed = sleeps.intervals.filter { !it.open && !it.suspect }

    fun isNight(t: Double): Boolean = phase.nightWindow?.contains(clock.hour(t)) ?: false

    fun flags(): List<String> = buildList {
        if (phase.disturbed) add("disturbed")
        if (phase.napRegime?.transitioning == true) add("nap-transition")
        if (quality.lowQuality) add("missing-logs")
    }

    fun confidence(samples: Int): NextSleep.Confidence = when {
        phase.disturbed || samples < 3 -> NextSleep.Confidence.LOW
        samples >= 8 -> NextSleep.Confidence.HIGH
        else -> NextSleep.Confidence.MEDIUM
    }
}
