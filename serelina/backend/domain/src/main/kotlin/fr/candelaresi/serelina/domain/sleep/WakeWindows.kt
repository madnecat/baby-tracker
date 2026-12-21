package fr.candelaresi.serelina.domain.sleep

/**
 * Un éveil entre deux sommeils (`observedWakeWindows` de la 0.20). [value] : [minutes] plafonné au 90e centile
 * quand il y a assez d'éveils (un éveil long mais réel pèse sans tout tirer) ; [excluded] : probablement un
 * sommeil oublié au milieu (rien de noté pendant longtemps), écarté de l'estimation.
 */
data class WakeWindow(
    val wokeAt: Double,
    val sleptAt: Double,
    val minutes: Double,
    val value: Double,
    val slot: DaySlot,
    val excluded: Boolean,
)

/** Moments de la journée (heure locale), utilisés seulement quand un rythme jour / nuit existe (phase 2 et plus). */
enum class DaySlot {
    MORNING, MIDDAY, AFTERNOON, EVENING, NIGHT;

    companion object {
        internal fun at(hour: Double): DaySlot = when {
            hour >= 5 && hour < 10 -> MORNING
            hour >= 10 && hour < 14 -> MIDDAY
            hour >= 14 && hour < 18 -> AFTERNOON
            hour >= 18 && hour < 21 -> EVENING
            else -> NIGHT
        }
    }
}

/** La part des éveils récents qui sentent l'oubli de saisie (dit aux parents, pas caché). */
data class DataQuality(val windows: Int, val suspect: Int, val lowQuality: Boolean)

internal object WakeWindows {
    /** Au-delà de ce multiple du maximum pour l'âge, un éveil est vérifié (voir la 0.20 pour le pourquoi). */
    private const val MISSING_LOG_RATIO = 2.2
    private const val DEAD_ZONE_FLOOR_MINUTES = 45.0

    fun observed(intervals: List<SleepInterval>, entries: List<SleepLogEntry>, ageWeeks: Int?, clock: SleepClock): List<WakeWindow> {
        val baseline = SleepGuidance.wakeWindowBaseline(ageWeeks ?: 0)
        val auditAbove = MISSING_LOG_RATIO * baseline.max
        val deadZone = maxOf(DEAD_ZONE_FLOOR_MINUTES, baseline.max) * MINUTE_MS
        val eventTimes = entries.map { it.start }.sorted()

        val windows = mutableListOf<WakeWindow>()
        for ((a, b) in intervals.zipWithNext()) {
            if (a.open || a.suspect || b.suspect) continue
            val wokeAt = a.end!!
            val sleptAt = b.start
            val minutes = (sleptAt - wokeAt) / MINUTE_MS
            if (minutes < 5) continue // deux appuis pour un seul sommeil
            val excluded = minutes > auditAbove && uncorroborated(eventTimes, wokeAt, sleptAt, deadZone)
            windows += WakeWindow(wokeAt, sleptAt, minutes, minutes, DaySlot.at(clock.hour(wokeAt)), excluded)
        }
        // Plafonner plutôt qu'écarter : un éveil long mais réel élargit la bande au lieu de disparaître.
        val kept = windows.filter { !it.excluded }
        if (kept.size < 5) return windows
        val cap = percentile(kept.map { it.minutes }, 90.0)!!
        return windows.map { if (it.excluded) it else it.copy(value = minOf(it.minutes, cap)) }
    }

    /** Rien de noté du tout, ou un long trou sans rien : un sommeil oublié, ou un moment non noté. */
    private fun uncorroborated(eventTimes: List<Double>, wokeAt: Double, sleptAt: Double, deadZone: Double): Boolean {
        val interior = eventTimes.filter { it > wokeAt && it < sleptAt }
        if (interior.isEmpty()) return true
        val points = listOf(wokeAt) + interior + sleptAt
        return points.zipWithNext { x, y -> y - x }.max() >= deadZone
    }

    fun quality(windows: List<WakeWindow>, now: Double, sinceDays: Int = 3): DataQuality {
        val recent = windows.filter { it.wokeAt >= now - sinceDays * DAY_MS }
        val suspect = recent.count { it.excluded }
        val lowQuality = recent.size >= 4 && suspect.toDouble() / recent.size > 0.25
        return DataQuality(recent.size, suspect, lowQuality)
    }
}

/** La fenêtre d'éveil estimée : un point et une demi-largeur, en minutes. */
internal data class WakeEstimate(
    val point: Double,
    val half: Double,
    val samples: Int,
    val personal: Boolean,
    val observations: List<WakeWindow>,
    val slotApplied: DaySlot? = null,
)

internal object WakeEstimator {
    /** Nombre d'observations propres à partir duquel les données de l'enfant remplacent tout à fait le repère d'âge. */
    private const val SHRINKAGE_FULL_AT = 10.0

    private fun shrinkWeight(n: Int): Double = minOf(1.0, n / SHRINKAGE_FULL_AT)

    /** Une médiane glissante (pas une moyenne pondérée), tirée vers le repère d'âge tant qu'il y a peu de données. */
    fun estimate(windows: List<WakeWindow>, baseline: SleepGuidance.WakeBaseline, disturbed: Boolean, now: Double): WakeEstimate {
        val kept = windows.filter { !it.excluded }
        var recent = kept.filter { it.wokeAt >= now - 7 * DAY_MS }
        if (recent.size < 5) recent = kept.filter { it.wokeAt >= now - 14 * DAY_MS }
        recent = recent.takeLast(12)

        val values = recent.map { it.value }
        // La bande vient de l'étalement *avant* le rejet des valeurs aberrantes.
        val spread = iqr(values)
        val clean = if (values.size >= 4 && spread > 0) {
            val m = median(values)!!
            values.filter { kotlin.math.abs(it - m) <= 1.5 * spread }
        } else {
            values
        }
        val n = clean.size
        var weight = shrinkWeight(n)
        if (disturbed) weight *= 0.5
        val own = median(clean)
        val point = if (own == null) baseline.mid else weight * own + (1 - weight) * baseline.mid
        var half = if (n >= 3) (0.95 * spread).coerceIn(20.0, 60.0) else maxOf(20.0, (baseline.max - baseline.min) / 2)
        if (disturbed) half *= SleepGuidance.DISTURBED_BAND_MULTIPLIER
        return WakeEstimate(point, half, n, personal = n >= 3, observations = recent)
    }

    /** Phase 2 et plus : rapprocher l'estimation du moment de la journée, seulement si les moments diffèrent vraiment. */
    fun slotAdjusted(estimate: WakeEstimate, slot: DaySlot): WakeEstimate {
        val bySlot = estimate.observations.groupBy({ it.slot }, { it.value })
        val groups = bySlot.values.filter { it.size >= 2 }
        if (groups.size < 2) return estimate
        val between = stdDev(groups.map { median(it)!! }).let { it * it }
        val within = groups.sumOf { stdDev(it).let { s -> s * s } } / groups.size
        if (!(between > SleepGuidance.SLOT_VARIANCE_RATIO_REQUIRED * within)) return estimate
        val own = bySlot[slot].orEmpty()
        if (own.isEmpty()) return estimate
        val w = shrinkWeight(own.size)
        return estimate.copy(point = w * median(own)!! + (1 - w) * estimate.point, slotApplied = slot)
    }
}
