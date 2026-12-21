package fr.candelaresi.serelina.domain.sleep

/** Une saisie vue par l'estimation de sommeil : son type (`sleep` ou autre) et ses heures, en millisecondes. */
data class SleepLogEntry(val isSleep: Boolean, val start: Double, val end: Double?)

/**
 * Un sommeil nettoyé. [effectiveEnd] : la fin, ou « maintenant » s'il tourne encore ; [open] : il tourne ;
 * [suspect] : à écarter de tout total (minuteur oublié, ou sommeil arrêté très tard qui en avale d'autres).
 */
data class SleepInterval(
    val start: Double,
    val end: Double?,
    val effectiveEnd: Double,
    val open: Boolean,
    val stale: Boolean,
    val suspect: Boolean,
)

/**
 * Les sommeils notés, rendus propres et sans chevauchement (`normalizeSleeps` de la 0.20, B-112). Un sommeil de
 * moins de 5 min est un appui par erreur ; deux sommeils qui se chevauchent sont fusionnés ; un minuteur
 * oublié (anormalement long au regard des sommeils des 14 derniers jours, 4 h au moins) est marqué suspect.
 */
class SleepIntervals private constructor(val intervals: List<SleepInterval>, val openSleep: SleepInterval?) {
    /** Minutes de sommeil dans `[from, to)`, chaque sommeil coupé aux bornes (un nouveau-né passe minuit). */
    fun minutesIn(from: Double, to: Double): Long =
        Math.round(intervals.filter { !it.suspect }.sumOf { overlapMs(it.start, it.effectiveEnd, from, to) } / MINUTE_MS)

    private class Raw(val start: Double, val end: Double?) {
        val open: Boolean get() = end == null
    }

    private class Merged(val start: Double, var end: Double?, var effectiveEnd: Double, var open: Boolean) {
        var stale = false
        var suspect = false
        fun frozen() = SleepInterval(start, end, effectiveEnd, open, stale, suspect)
    }

    companion object {
        private const val MIN_SLEEP_MINUTES = 5.0

        fun of(entries: List<SleepLogEntry>, now: Double): SleepIntervals {
            val raw = entries.asSequence()
                .filter { it.isSleep }
                .filter { e -> e.end == null || (e.end > e.start && e.end - e.start >= MIN_SLEEP_MINUTES * MINUTE_MS) }
                .map { Raw(it.start, it.end) }
                .sortedBy { it.start }
                .toList()
            val swallowers = swallowers(raw)
            val merged = merge(raw.filter { it !in swallowers }, now)
            markSuspects(merged, now)
            // Ajoutés seulement maintenant : ils ne faussent pas le seuil « sommeil normal » ci-dessus.
            val all = merged + swallowers.map { e ->
                Merged(e.start, e.end, e.end!!, open = false).apply { stale = true; suspect = true }
            }
            val ordered = if (swallowers.isEmpty()) all else all.sortedWith(compareBy<Merged> { it.start }.thenBy { !it.suspect })
            val intervals = ordered.map { it.frozen() }
            // Le dernier sommeil ouvert est le seul qui tourne peut-être vraiment.
            return SleepIntervals(intervals, intervals.lastOrNull { it.open })
        }

        /**
         * Un minuteur oublié puis arrêté bien plus tard couvre un jour ou plus : s'il contient au moins deux sommeils
         * séparés (avec un vrai éveil entre eux), ce n'est pas un seul sommeil continu.
         */
        private fun swallowers(raw: List<Raw>): Set<Raw> = raw.withIndex().filter { (i, e) ->
            if (e.open) return@filter false
            var groups = 0
            var groupEnd = Double.NEGATIVE_INFINITY
            var j = i + 1
            while (j < raw.size && raw[j].start <= e.end!!) {
                val f = raw[j]
                j += 1
                if (f.open || f.end!! > e.end) continue
                if (f.start >= groupEnd + MIN_SLEEP_MINUTES * MINUTE_MS) groups += 1
                groupEnd = maxOf(groupEnd, f.end)
            }
            groups >= 2
        }.map { it.value }.toSet()

        private fun merge(raw: List<Raw>, now: Double): MutableList<Merged> {
            val merged = mutableListOf<Merged>()
            for (s in raw) {
                val prev = merged.lastOrNull()
                val effectiveEnd = s.end ?: maxOf(now, s.start)
                if (prev != null && s.start <= prev.effectiveEnd) {
                    if (prev.open) {
                        // Un minuteur encore ouvert quand un sommeil plus récent a été noté n'a jamais été arrêté :
                        // coupé au sommeil suivant et laissé seul, marqué « oublié ».
                        prev.effectiveEnd = minOf(prev.effectiveEnd, s.start)
                        prev.stale = true
                    } else {
                        prev.effectiveEnd = maxOf(prev.effectiveEnd, effectiveEnd)
                        prev.end = if (s.open) null else maxOf(prev.end!!, s.end!!)
                        prev.open = s.open
                        continue
                    }
                }
                merged += Merged(s.start, s.end, effectiveEnd, s.open)
            }
            return merged
        }

        /** « Anormalement long » : jugé sur les sommeils de cet enfant (14 derniers jours), au moins 4 h. */
        private fun markSuspects(merged: List<Merged>, now: Double) {
            val recent = merged.filter { !it.open && it.start >= now - 14 * DAY_MS }.map { it.end!! - it.start }
            val p90 = percentile(recent, 90.0)
            val threshold = maxOf(4 * HOUR_MS, if (p90 != null) 2 * p90 else 0.0)
            merged.filter { it.open && (it.stale || now - it.start > threshold) }.forEach { it.suspect = true }
        }
    }
}
