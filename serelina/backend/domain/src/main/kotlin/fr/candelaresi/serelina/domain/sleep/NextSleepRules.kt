package fr.candelaresi.serelina.domain.sleep

/** Les quatre cas de `predictNextSleep` (0.20), un par fonction. */
internal class NextSleepRules(private val c: Context) {
    private val lastClosed = c.closed.lastOrNull()

    fun predict(): NextSleep {
        val open = c.sleeps.openSleep
        return when {
            open != null && open.suspect -> unknown(lastClosed?.end, asleepSince = open.start, flags = listOf("suspect-running-sleep"), suspect = true)
            open != null -> asleep(open)
            lastClosed == null -> unknown(null, null, c.flags())
            // Rien de noté depuis un jour : la saisie s'est arrêtée, pas l'enfant qui veille depuis.
            c.now - lastClosed.end!! > DAY_MS -> unknown(lastClosed.end, null, c.flags() + "stale-history", stale = true)
            else -> awake(lastClosed)
        }
    }

    private fun base(
        state: NextSleep.State,
        kind: NextSleep.Kind? = null,
        from: Double? = null,
        to: Double? = null,
        point: Double? = null,
        minutes: Double? = null,
        confidence: NextSleep.Confidence = NextSleep.Confidence.LOW,
        lastWakeAt: Double? = null,
        asleepSince: Double? = null,
        personal: Boolean = false,
        samples: Int = 0,
        flags: List<String>,
    ) = NextSleep(
        state = state, kind = kind, from = from?.instant(), to = to?.instant(), point = point?.instant(), minutes = minutes,
        pastTypical = false, confidence = confidence, lastWakeAt = lastWakeAt?.instant(), asleepSince = asleepSince?.instant(),
        staleHistory = false, suspectRunningSleep = false, phase = c.phase, lowQuality = c.quality.lowQuality,
        personal = personal, samples = samples, slot = null, adjustments = emptyList(), flags = flags,
    )

    private fun unknown(lastWakeAt: Double?, asleepSince: Double?, flags: List<String>, stale: Boolean = false, suspect: Boolean = false) =
        base(NextSleep.State.UNKNOWN, lastWakeAt = lastWakeAt, asleepSince = asleepSince, flags = flags)
            .copy(staleHistory = stale, suspectRunningSleep = suspect)

    /** Endormi : quand se réveillera-t-il, d'après ses sommeils récents du même genre (nuit ou jour). */
    private fun asleep(open: SleepInterval): NextSleep {
        val night = c.isNight(open.start)
        val durations = c.closed
            .filter { it.start >= c.now - 14 * DAY_MS && (c.phase.phase < 2 || c.isNight(it.start) == night) }
            .map { (it.end!! - it.start) / MINUTE_MS }
        val typical = median(durations) ?: (c.baseline.mid * 2)
        val half = if (durations.size >= 3) (0.95 * iqr(durations)).coerceIn(20.0, 90.0) else 45.0
        val elapsed = (c.now - open.start) / MINUTE_MS
        // Les deux bords au plus tôt « maintenant » : il dort encore, une fenêtre passée s'afficherait à l'envers.
        return base(
            NextSleep.State.ASLEEP,
            kind = if (c.phase.phase >= 2 && night) NextSleep.Kind.NIGHT else NextSleep.Kind.SLEEP,
            from = open.start + maxOf(typical - half, elapsed) * MINUTE_MS,
            to = open.start + maxOf(typical + half, elapsed + 10) * MINUTE_MS,
            point = open.start + typical * MINUTE_MS,
            minutes = typical,
            confidence = c.confidence(durations.size),
            lastWakeAt = lastClosed?.end,
            asleepSince = open.start,
            personal = durations.size >= 3,
            samples = durations.size,
            flags = c.flags(),
        ).copy(pastTypical = elapsed > typical + half)
    }

    private fun awake(last: SleepInterval): NextSleep {
        val lastWakeAt = last.end!!
        var estimate = WakeEstimator.estimate(c.windows, c.baseline, c.phase.disturbed, c.now)
        if (c.phase.phase >= 2) estimate = WakeEstimator.slotAdjusted(estimate, DaySlot.at(c.clock.hour(lastWakeAt)))
        var minutes = estimate.point
        val adjustments = mutableListOf<String>()
        if (c.phase.phase >= 2 && !c.isNight(last.start) && (last.end - last.start) / MINUTE_MS < SleepGuidance.SHORT_NAP_MINUTES) {
            minutes *= SleepGuidance.SHORT_NAP_PENALTY // un cycle incomplet n'achète pas une fenêtre entière
            adjustments += "short-nap"
        }
        if (c.phase.phase >= 3) minutes = sleepBalance(minutes, adjustments)
        val point = lastWakeAt + minutes * MINUTE_MS
        val half = estimate.half * MINUTE_MS
        return base(
            if (c.now > point + half) NextSleep.State.OVERDUE else NextSleep.State.AWAKE,
            kind = kindAt(point),
            from = point - half,
            to = point + half,
            point = point,
            minutes = minutes,
            confidence = c.confidence(estimate.samples),
            lastWakeAt = lastWakeAt,
            personal = estimate.personal,
            samples = estimate.samples,
            flags = c.flags(),
        ).copy(slot = estimate.slotApplied, adjustments = adjustments)
    }

    /** Phase 3 : un écart de plus de 90 min avec le sommeil attendu à cette heure raccourcit ou allonge l'éveil de 10 %. */
    private fun sleepBalance(minutes: Double, adjustments: MutableList<String>): Double {
        val dayStart = c.clock.startOfDay(c.now)
        val sleptToday = c.sleeps.minutesIn(dayStart, c.now)
        val target = SleepGuidance.totalSleepTarget(SleepClock.ageInMonths(c.dateOfBirth, c.now) ?: 6.0)
        val expected = target.mid * ((c.now - dayStart) / DAY_MS)
        return when {
            sleptToday < expected - 90 -> minutes * 0.9.also { adjustments += "sleep-debt" }
            sleptToday > expected + 90 -> minutes * 1.1.also { adjustments += "sleep-surplus" }
            else -> minutes
        }
    }

    private fun kindAt(point: Double): NextSleep.Kind {
        if (c.phase.phase < 2) return NextSleep.Kind.SLEEP
        if (c.isNight(point)) return NextSleep.Kind.NIGHT
        return if (c.clock.hour(point) > SleepGuidance.napCutoffHour(c.ageWeeks ?: 0)) NextSleep.Kind.NIGHT else NextSleep.Kind.NAP
    }
}
