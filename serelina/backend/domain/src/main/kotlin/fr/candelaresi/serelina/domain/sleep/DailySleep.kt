package fr.candelaresi.serelina.domain.sleep

/**
 * Une ligne par jour local : la forme du sommeil ce jour-là (`dailySummaries` de la 0.20). Un sommeil compte pour
 * le jour de son début reculé de 7 h : une nuit commencée à 23 h 10 et le réveil de 2 h 40 vont au même jour.
 * Un sommeil est « nocturne » si son milieu tombe entre 19 h et 7 h.
 */
internal data class DailySleep(
    val dayStart: Double,
    val hasData: Boolean,
    val nocturnalLongest: Double,
    val otherMedian: Double,
    val napCount: Int,
    val totalMinutes: Double,
) {
    /** La nuit s'est-elle consolidée ? Rapporté aux autres sommeils de l'enfant, sans nombre d'heures absolu. */
    fun nightConsolidated(): Boolean {
        if (!hasData) return false
        if (nocturnalLongest < SleepGuidance.NIGHT_CONSOLIDATION_FLOOR_MINUTES) return false
        if (otherMedian == 0.0) return true
        return nocturnalLongest >= SleepGuidance.NIGHT_CONSOLIDATION_RATIO * otherMedian
    }

    companion object {
        fun of(intervals: List<SleepInterval>, now: Double, clock: SleepClock, days: Int = 22): List<DailySleep> {
            val firstDay = clock.startOfDay(clock.addDays(now, -(days - 1)))
            val starts = (0 until days).map { clock.startOfDay(clock.addDays(firstDay, it)) }
            val byDay = starts.associateBy({ clock.date(it) }, { mutableListOf<Triple<Double, Boolean, Double>>() })
            for (s in intervals) {
                if (s.suspect) continue
                val row = byDay[clock.date(s.start - 7 * HOUR_MS)] ?: continue
                val duration = (s.effectiveEnd - s.start) / MINUTE_MS
                val midHour = clock.hour((s.start + s.effectiveEnd) / 2)
                row += Triple(duration, midHour >= 19 || midHour < 7, s.start)
            }
            return starts.distinctBy { clock.date(it) }.map { dayStart ->
                val sleeps = byDay.getValue(clock.date(dayStart))
                val nocturnal = sleeps.filter { it.second }.map { it.first }
                val naps = sleeps.filter { !it.second }.map { it.first }
                DailySleep(
                    dayStart = dayStart,
                    hasData = sleeps.isNotEmpty(),
                    nocturnalLongest = nocturnal.maxOrNull() ?: 0.0,
                    otherMedian = median(naps) ?: 0.0,
                    napCount = naps.size,
                    totalMinutes = sleeps.sumOf { it.first },
                )
            }
        }
    }
}
