package fr.candelaresi.serelina.ui.contraction

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class SeriesScaleTest {
    @Test
    fun les_graduations_sont_rondes_et_couvrent_le_plus_long_ecart() {
        assertEquals(listOf(5.minutes, 10.minutes, 15.minutes), GapScale(11.minutes).levels)
        assertEquals(listOf(1.minutes), GapScale(40.seconds).levels)
        // Même avec une contraction oubliée.
        for (longest in listOf(75.minutes, 8.hours, 72.hours)) {
            val scale = GapScale(longest)
            assertTrue(scale.top >= longest && scale.levels.size <= 3, "$longest : ${scale.levels}")
        }
    }

    @Test
    fun quatre_heures_rondes_au_plus_sous_le_graphique() {
        val start = Instant.parse("2025-12-02T01:15:00Z")
        val hours = hoursBetween(start, start + 2.hours)
        assertEquals(listOf("01:30", "02:00", "02:30", "03:00"), hours.map { "$it".substring(11, 16) })
        assertEquals(listOf(start), hoursBetween(start, start + 4.minutes))
    }
}
