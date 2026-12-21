package fr.candelaresi.serelina.domain.sleep

/**
 * Les repères par âge et les réglages provisoires de la 0.20 (`web/src/lib/sleepGuidance.js`), repris tels
 * quels (B-112, sans refonte : décision de Thomas du 2026-12-09). Ce sont des points de départ de
 * l'estimation, jamais des normes montrées aux parents (design/decisions.md : pas de verdict).
 */
internal object SleepGuidance {
    data class WakeBaseline(val min: Double, val max: Double) {
        val mid: Double get() = (min + max) / 2
    }

    data class SleepTarget(val min: Double, val max: Double) {
        val mid: Double get() = (min + max) / 2
    }

    private data class WakeRow(val maxWeeks: Int, val min: Int, val max: Int)

    private val WAKE_WINDOWS_BY_AGE = listOf(
        WakeRow(4, 30, 60), WakeRow(8, 45, 75), WakeRow(12, 60, 90), WakeRow(16, 75, 120), WakeRow(24, 105, 150),
        WakeRow(36, 150, 210), WakeRow(52, 180, 240), WakeRow(78, 240, 360), WakeRow(Int.MAX_VALUE, 300, 420),
    )

    private data class TotalRow(val maxMonths: Double, val minHours: Int, val maxHours: Int)

    private val TOTAL_SLEEP_BY_AGE = listOf(
        TotalRow(4.0, 14, 17), TotalRow(12.0, 12, 16), TotalRow(24.0, 11, 14), TotalRow(Double.MAX_VALUE, 10, 13),
    )

    /** Fenêtre d'éveil de départ, en minutes, pour un âge en semaines. */
    fun wakeWindowBaseline(ageWeeks: Int): WakeBaseline {
        val row = WAKE_WINDOWS_BY_AGE.firstOrNull { ageWeeks < it.maxWeeks } ?: WAKE_WINDOWS_BY_AGE.last()
        return WakeBaseline(row.min.toDouble(), row.max.toDouble())
    }

    /** Sommeil total sur 24 h, en minutes, pour un âge en mois. */
    fun totalSleepTarget(ageMonths: Double): SleepTarget {
        val row = TOTAL_SLEEP_BY_AGE.firstOrNull { ageMonths < it.maxMonths } ?: TOTAL_SLEEP_BY_AGE.last()
        return SleepTarget(row.minHours * 60.0, row.maxHours * 60.0)
    }

    /** Après cette heure locale, un sommeil prévu est la nuit, pas une sieste. */
    fun napCutoffHour(ageWeeks: Int): Double = when {
        ageWeeks < 26 -> 17.5
        ageWeeks < 52 -> 16.5
        else -> 15.5
    }

    // PROVISIONAL_TUNABLES de la 0.20.
    const val NIGHT_CONSOLIDATION_RATIO = 2.0
    const val NIGHT_CONSOLIDATION_FLOOR_MINUTES = 180.0
    const val NIGHT_CONSOLIDATION_DAYS_REQUIRED = 5
    const val PHASE2_MIN_AGE_WEEKS = 8
    const val NAP_REGIME_MAX_STD_DEV = 0.45
    const val NAP_REGIME_DAYS_REQUIRED = 5
    const val PHASE3_MIN_AGE_WEEKS = 16
    const val DEMOTION_FAILING_DAYS_REQUIRED = 13
    const val DEMOTION_WINDOW_DAYS = 14
    const val RUPTURE_MAD_THRESHOLD = 3.0
    const val RUPTURE_RECENT_DAYS = 3
    const val RUPTURE_BASELINE_DAYS = 10
    const val DISTURBED_BAND_MULTIPLIER = 1.5
    const val SHORT_NAP_MINUTES = 30.0
    const val SHORT_NAP_PENALTY = 0.85
    const val SLOT_VARIANCE_RATIO_REQUIRED = 1.5
}
