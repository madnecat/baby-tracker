package fr.candelaresi.serelina.domain.contraction

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.event.Intensity
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Les cas obligatoires de docs/v1/tests.md, « Séries de contractions » (B-111).
class ContractionSeriesTest {
    private val t0 = Instant.parse("2026-12-02T01:15:00Z")

    /** Une contraction qui commence [atMin] minutes après t0 et dure [seconds] secondes (`null` : en cours). */
    private fun c(atMin: Long, seconds: Long? = 60, intensity: Intensity? = null): Contraction {
        val start = t0.plus(Duration.ofMinutes(atMin))
        return Contraction(EventId.random(), start, seconds?.let { start.plusSeconds(it) }, intensity)
    }

    private fun minutes(n: Long) = Duration.ofMinutes(n)

    @Test
    fun `aucune contraction, aucune serie`() {
        assertEquals(emptyList(), ContractionSeries.group(emptyList()))
    }

    @Test
    fun `59 min de calme apres la fin, meme serie`() {
        // Fin de la première à 1 min ; la suivante commence 59 min plus tard.
        val series = ContractionSeries.group(listOf(c(0), c(60)))
        assertEquals(1, series.size)
        assertEquals(2, series.single().count)
    }

    @Test
    fun `60 min de calme, nouvelle serie`() {
        val series = ContractionSeries.group(listOf(c(0), c(61)))
        assertEquals(listOf(1, 1), series.map { it.count })
    }

    @Test
    fun `61 min de calme, nouvelle serie`() {
        val series = ContractionSeries.group(listOf(c(0), c(62)))
        assertEquals(2, series.size)
    }

    @Test
    fun `le calme se compte depuis la plus tardive des fins`() {
        // Heures corrigées qui se chevauchent : la première finit après la deuxième.
        val long = c(0, seconds = 30 * 60)
        val short = c(5, seconds = 60)
        val next = c(85) // 55 min après la fin de la longue, 79 min après la fin de la courte
        assertEquals(1, ContractionSeries.group(listOf(long, short, next)).size)
    }

    @Test
    fun `ecarts debut a debut, durees et ordre`() {
        val list = listOf(c(11, 50), c(0, 40), c(5, 45))
        val series = ContractionSeries.group(list).single()
        assertEquals(listOf(null, minutes(5), minutes(6)), series.entries.map { it.gapFromPrevious })
        val gaps = series.gaps!!
        assertEquals(minutes(5) to minutes(6), gaps.first to gaps.last)
        assertEquals(minutes(5) to minutes(6), gaps.min to gaps.max)
        assertEquals(Duration.ofSeconds(330), gaps.mean)
        val durations = series.durations!!
        assertEquals(Duration.ofSeconds(40) to Duration.ofSeconds(50), durations.first to durations.last)
        assertEquals(Duration.ofSeconds(45), durations.mean)
        assertEquals(t0, series.startedAt)
        assertEquals(t0.plus(minutes(11)).plusSeconds(50), series.endedAt)
    }

    @Test
    fun `une seule contraction n'a pas d'ecart`() {
        val series = ContractionSeries.group(listOf(c(0))).single()
        assertNull(series.gaps)
        assertEquals(Duration.ofSeconds(60), series.durations!!.mean)
    }

    @Test
    fun `contraction en cours sans duree, la serie est en cours et garde les suivantes`() {
        val running = c(10, seconds = null)
        val series = ContractionSeries.group(listOf(c(0), running)).single()
        assertNull(series.endedAt)
        assertTrue(series.isOngoing(t0.plus(Duration.ofHours(5))))
        assertEquals(minutes(10), series.entries.last().gapFromPrevious)
        assertEquals(1, series.durations!!.first.toMinutes().toInt()) // seule la finie compte
        // Une contraction notée après coup, après celle qui tourne, reste dans la même série.
        assertEquals(1, ContractionSeries.group(listOf(c(0), running, c(200))).size)
    }

    @Test
    fun `serie en cours jusqu'a 1 h apres la fin de la derniere`() {
        val series = ContractionSeries.group(listOf(c(0))).single()
        val end = t0.plusSeconds(60)
        assertTrue(series.isOngoing(end.plus(minutes(59))))
        assertFalse(series.isOngoing(end.plus(minutes(60))))
    }

    @Test
    fun `intensite facultative gardee telle quelle`() {
        val series = ContractionSeries.group(listOf(c(0, intensity = Intensity.STRONG), c(5))).single()
        assertEquals(listOf(Intensity.STRONG, null), series.entries.map { it.contraction.intensity })
    }

    @Test
    fun `une contraction supprimee coupe la serie en deux`() {
        val middle = c(40)
        val all = listOf(c(0), middle, c(80))
        assertEquals(1, ContractionSeries.group(all).size)
        assertEquals(2, ContractionSeries.group(all - middle).size)
    }

    @Test
    fun `une contraction corrigee qui comble le calme reunit deux series`() {
        val first = c(0)
        val moved = c(150)
        val last = c(100)
        assertEquals(2, ContractionSeries.group(listOf(first, moved, last)).size)
        val corrected = moved.copy(startedAt = t0.plus(minutes(50)), endedAt = t0.plus(minutes(51)))
        assertEquals(1, ContractionSeries.group(listOf(first, corrected, last)).size)
    }

    @Test
    fun `l'identifiant d'une serie est celui de sa premiere contraction`() {
        val first = c(0)
        val second = c(5)
        val series = ContractionSeries.group(listOf(second, first)).single()
        assertEquals(first.id, series.id)
        assertTrue(series.contains(second.id))
    }

    @Test
    fun `durees tronquees a la seconde, la moyenne reste entre la plus courte et la plus longue`() {
        val a = Contraction(EventId.random(), t0, t0.plusMillis(59_600), null)
        val b = Contraction(EventId.random(), t0.plusMillis(119_200), t0.plusMillis(178_800), null)
        val durations = ContractionSeries.group(listOf(a, b)).single().durations!!
        assertEquals(59L to 59L, durations.min.seconds to durations.max.seconds)
        assertEquals(59L, durations.mean.seconds)
    }
}
