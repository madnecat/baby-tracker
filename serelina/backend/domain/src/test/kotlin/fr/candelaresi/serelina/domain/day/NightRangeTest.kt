package fr.candelaresi.serelina.domain.day

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NightRangeTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val range = NightRange(LocalTime.of(19, 0), LocalTime.of(7, 0), paris)

    @Test
    fun `la nuit du passage a l'heure d'ete dure onze heures et appartient au matin`() {
        val night = range.nightEndingOn(LocalDate.parse("2026-03-29"))
        assertEquals(Instant.parse("2026-03-28T18:00:00Z") to Instant.parse("2026-03-29T05:00:00Z"), night.from to night.to)
        assertEquals(night, range.current(Instant.parse("2026-03-29T01:30:00Z")))
        assertEquals(night, range.current(Instant.parse("2026-03-28T22:00:00Z")))
    }

    @Test
    fun `matin pendant cinq heures apres la fin de la nuit, puis journee`() {
        assertNull(range.current(Instant.parse("2026-03-29T06:30:00Z")))
        assertTrue(range.isMorning(Instant.parse("2026-03-29T06:30:00Z")))
        assertFalse(range.isMorning(Instant.parse("2026-03-29T10:00:00Z")))
        assertEquals(LocalDate.parse("2026-03-29"), range.lastEnded(Instant.parse("2026-03-29T05:00:00Z")).morning)
        assertEquals(LocalDate.parse("2026-03-28"), range.lastEnded(Instant.parse("2026-03-29T04:59:00Z")).morning)
    }

    @Test
    fun `une plage qui ne passe pas minuit`() {
        val late = NightRange(LocalTime.of(0, 30), LocalTime.of(6, 0), paris)
        val night = late.nightEndingOn(LocalDate.parse("2026-06-15"))
        assertEquals(Instant.parse("2026-06-14T22:30:00Z") to Instant.parse("2026-06-15T04:00:00Z"), night.from to night.to)
        assertTrue(late.isNight(Instant.parse("2026-06-15T00:00:00Z")))
        assertFalse(late.isNight(Instant.parse("2026-06-14T21:00:00Z")))
    }

    @Test
    fun `un debut de plage dans l'heure sautee ne fait pas d'erreur`() {
        val gap = NightRange(LocalTime.of(2, 30), LocalTime.of(6, 0), paris)
        // 03:10 le 29 mars (01:10Z) : l'heure dit « nuit », mais la nuit commence à 03:30 (02:30 n'existe pas).
        assertNull(gap.current(Instant.parse("2026-03-29T01:10:00Z")))
        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), gap.current(Instant.parse("2026-03-29T02:00:00Z"))?.from)
    }
}
