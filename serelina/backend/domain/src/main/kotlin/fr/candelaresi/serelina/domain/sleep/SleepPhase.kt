package fr.candelaresi.serelina.domain.sleep

import java.time.LocalDate

/** Le régime de siestes (phase 3) : leur nombre habituel, et s'il est en train de changer. */
data class NapRegime(val naps: Int, val transitioning: Boolean)

/** Où tombe la nuit de cet enfant, mesurée (8 h d'affilée qui contiennent le plus de sommeil sur 14 jours). */
data class NightWindow(val startHour: Int, val endHour: Int) {
    internal fun contains(hour: Double): Boolean =
        if (startHour < endHour) hour >= startHour && hour < endHour else hour >= startHour || hour < endHour
}

/**
 * La phase du sommeil (`detectPhase` de la 0.20, B-112) : 1 sans rythme, 2 une vraie nuit, 3 un régime de siestes
 * stable. Rien n'est stocké : tout est rejoué depuis les saisies. Une phase se gagne sur 5 jours sur 7 et ne se
 * perd qu'après 13 mauvais jours sur 14 ; un jour « perturbé » (dents, voyage…) ne compte pas pour la perdre.
 * Sert à l'estimation du prochain sommeil et à la suggestion « Nuit et siestes » (phase 2 et plus).
 */
data class SleepPhase(
    val phase: Int,
    val disturbed: Boolean,
    val disturbanceReason: String?,
    val daysOfData: Int,
    val napRegime: NapRegime?,
    val nightWindow: NightWindow?,
)

internal object SleepPhases {
    private data class Disturbance(val disturbed: Boolean, val reason: String?)

    fun detect(intervals: List<SleepInterval>, windows: List<WakeWindow>, dateOfBirth: LocalDate?, now: Double, clock: SleepClock): SleepPhase {
        val summaries = DailySleep.of(intervals, now, clock)
        // Les jours sans rien de noté sont sautés : 7 jours *avec des données*, pas 7 jours du calendrier.
        val evaluable = summaries.filter { it.hasData }
        var phase = 1
        var failWindow = ArrayDeque<Boolean>()
        for ((i, day) in evaluable.withIndex()) {
            val at = minOf(now, day.dayStart + DAY_MS)
            val dayDisturbed = disturbanceAt(windows, summaries, at).disturbed
            val ageWeeks = SleepClock.ageInWeeks(dateOfBirth, day.dayStart) ?: 999
            val window7 = evaluable.subList(maxOf(0, i - 6), i + 1)
            val consolidatedDays = window7.count { it.nightConsolidated() }
            var target = 1
            if (consolidatedDays >= SleepGuidance.NIGHT_CONSOLIDATION_DAYS_REQUIRED && ageWeeks >= SleepGuidance.PHASE2_MIN_AGE_WEEKS) {
                target = 2
                if (napRegimeStable(window7) && ageWeeks >= SleepGuidance.PHASE3_MIN_AGE_WEEKS) target = 3
            }
            if (target > phase) {
                phase = target
                failWindow = ArrayDeque()
            } else if (!dayDisturbed) {
                failWindow.addLast(target < phase)
                if (failWindow.size > SleepGuidance.DEMOTION_WINDOW_DAYS) failWindow.removeFirst()
                if (failWindow.count { it } >= SleepGuidance.DEMOTION_FAILING_DAYS_REQUIRED) {
                    phase = maxOf(1, phase - 1)
                    failWindow = ArrayDeque()
                }
            }
        }
        val disturbance = disturbanceAt(windows, summaries, now)
        val napCounts = evaluable.takeLast(7).map { it.napCount.toDouble() }
        return SleepPhase(
            phase = phase,
            disturbed = disturbance.disturbed,
            disturbanceReason = disturbance.reason,
            daysOfData = evaluable.size,
            napRegime = if (phase >= 3 && napCounts.isNotEmpty()) {
                NapRegime(jsRound(median(napCounts)!!), stdDev(napCounts) > SleepGuidance.NAP_REGIME_MAX_STD_DEV)
            } else {
                null
            },
            nightWindow = if (phase >= 2) nightWindow(intervals, now, clock) else null,
        )
    }

    /** `Math.round` de JavaScript : 2,5 → 3, −2,5 → −2. */
    private fun jsRound(x: Double): Int = kotlin.math.floor(x + 0.5).toInt()

    private fun napRegimeStable(window: List<DailySleep>): Boolean {
        val withData = window.filter { it.hasData }
        if (withData.size < SleepGuidance.NAP_REGIME_DAYS_REQUIRED) return false
        val counts = withData.map { it.napCount.toDouble() }
        if ((median(counts) ?: 0.0) < 1) return false
        return stdDev(counts) <= SleepGuidance.NAP_REGIME_MAX_STD_DEV
    }

    /** L'étalement d'une base, avec un plancher à 5 % de sa médiane (un enfant métronome a un écart nul). */
    private fun baselineScale(values: List<Double>): Double = maxOf(mad(values), 0.05 * kotlin.math.abs(median(values) ?: 0.0))

    /** Le sommeil est-il perturbé à [at] ? Un z-score robuste contre la base récente de l'enfant lui-même. */
    private fun disturbanceAt(windows: List<WakeWindow>, summaries: List<DailySleep>, at: Double): Disturbance {
        val recentFrom = at - SleepGuidance.RUPTURE_RECENT_DAYS * DAY_MS
        val baseFrom = at - (SleepGuidance.RUPTURE_RECENT_DAYS + SleepGuidance.RUPTURE_BASELINE_DAYS) * DAY_MS
        val recentW = windows.filter { !it.excluded && it.wokeAt > recentFrom && it.wokeAt <= at }
        val baseW = windows.filter { !it.excluded && it.wokeAt > baseFrom && it.wokeAt <= recentFrom }
        if (recentW.size >= 4 && baseW.size >= 6) {
            val baseValues = baseW.map { it.value }
            val scale = baselineScale(baseValues)
            if (scale > 0) {
                val z = kotlin.math.abs(median(recentW.map { it.value })!! - median(baseValues)!!) / scale
                if (z > SleepGuidance.RUPTURE_MAD_THRESHOLD) return Disturbance(true, "wake-windows")
            }
        }
        // Une nuit qui se défait se voit dans les nuits avant de se voir dans les éveils.
        val days = summaries.filter { it.hasData && it.dayStart <= at }
        val recentD = days.takeLast(SleepGuidance.RUPTURE_RECENT_DAYS).map { it.nocturnalLongest }
        val baseD = jsSlice(days, -(SleepGuidance.RUPTURE_RECENT_DAYS + SleepGuidance.RUPTURE_BASELINE_DAYS), -SleepGuidance.RUPTURE_RECENT_DAYS)
            .map { it.nocturnalLongest }
        if (recentD.size >= 2 && baseD.size >= 5) {
            val scale = baselineScale(baseD)
            val baseMedian = median(baseD)!!
            val recentMedian = median(recentD)!!
            if (scale > 0 && recentMedian < baseMedian) {
                val z = kotlin.math.abs(recentMedian - baseMedian) / scale
                if (z > SleepGuidance.RUPTURE_MAD_THRESHOLD) return Disturbance(true, "nights")
            }
        }
        return Disturbance(false, null)
    }

    /** `Array.prototype.slice` avec des indices négatifs. */
    private fun <T> jsSlice(list: List<T>, start: Int, end: Int): List<T> {
        val from = if (start < 0) maxOf(0, list.size + start) else minOf(start, list.size)
        val to = if (end < 0) maxOf(0, list.size + end) else minOf(end, list.size)
        return if (from < to) list.subList(from, to) else emptyList()
    }

    /** Les 8 heures de l'horloge qui contiennent le plus de sommeil sur les 14 derniers jours (19 h à défaut). */
    fun nightWindow(intervals: List<SleepInterval>, now: Double, clock: SleepClock, lengthHours: Int = 8): NightWindow {
        val minutesByHour = IntArray(24)
        val from = now - 14 * DAY_MS
        for (s in intervals) {
            if (s.suspect) continue
            var t = maxOf(s.start, from)
            while (t < s.effectiveEnd) {
                minutesByHour[clock.hourOfDay(t)] += 30
                t += 30 * MINUTE_MS
            }
        }
        var bestStart = 19
        var bestTotal = -1
        for (h in 0 until 24) {
            val total = (0 until lengthHours).sumOf { minutesByHour[(h + it) % 24] }
            if (total > bestTotal) {
                bestStart = h
                bestTotal = total
            }
        }
        return NightWindow(bestStart, (bestStart + lengthHours) % 24)
    }
}
