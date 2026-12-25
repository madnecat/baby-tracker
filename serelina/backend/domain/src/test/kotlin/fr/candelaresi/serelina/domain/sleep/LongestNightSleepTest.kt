package fr.candelaresi.serelina.domain.sleep

import fr.candelaresi.serelina.domain.day.CalendarDays
import fr.candelaresi.serelina.domain.day.NightRange
import fr.candelaresi.serelina.domain.journal.JournalGroup
import fr.candelaresi.serelina.domain.journal.JournalPeriod
import fr.candelaresi.serelina.domain.journal.JournalRecord
import fr.candelaresi.serelina.domain.trends.TrendChart
import fr.candelaresi.serelina.domain.trends.TrendCharts
import fr.candelaresi.serelina.domain.trends.TrendDays
import fr.candelaresi.serelina.domain.trends.TrendInput
import fr.candelaresi.serelina.domain.today.NightSummary
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Le plus long sommeil de nuit, le même dans le Journal (mois), les Tendances (« Nuit et siestes ») et le résumé de la nuit d'Aujourd'hui. */
class LongestNightSleepTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val defaultNight = NightRange(LocalTime.of(19, 0), LocalTime.of(7, 0), zone)
    private val now = local("2026-11-20T12:00")

    @Test
    fun `une pause de moins de 10 min ne coupe pas le sommeil et compte dedans`() {
        assertLongest(365, "2026-11-17T20:00" to "2026-11-17T23:00", "2026-11-17T23:05" to "2026-11-18T02:05")
    }

    @Test
    fun `plusieurs pauses courtes se suivent`() {
        assertLongest(
            376,
            "2026-11-17T20:00" to "2026-11-17T22:00",
            "2026-11-17T22:09" to "2026-11-18T00:09",
            "2026-11-18T00:16" to "2026-11-18T02:16",
        )
    }

    @Test
    fun `une pause de 10 min est un reveil`() {
        assertLongest(180, "2026-11-17T20:00" to "2026-11-17T23:00", "2026-11-17T23:10" to "2026-11-18T02:00")
    }

    @Test
    fun `commence avant la fin de la nuit, il compte jusqu'au vrai reveil`() {
        assertLongest(150, "2026-11-18T05:00" to "2026-11-18T07:30")
    }

    @Test
    fun `rendormi apres la fin de la nuit, c'est une sieste`() {
        assertLongest(110, "2026-11-18T05:00" to "2026-11-18T06:50", "2026-11-18T07:15" to "2026-11-18T10:00")
    }

    @Test
    fun `une pause courte a cheval sur la fin de la nuit ne coupe pas le sommeil`() {
        assertLongest(180, "2026-11-18T05:00" to "2026-11-18T06:55", "2026-11-18T07:02" to "2026-11-18T08:00")
    }

    @Test
    fun `la fin de la nuit est celle du foyer`() {
        val sleeps = arrayOf("2026-11-18T05:00" to "2026-11-18T06:50", "2026-11-18T07:15" to "2026-11-18T10:00")
        assertLongest(165, *sleeps, night = NightRange(LocalTime.of(20, 0), LocalTime.of(8, 0), zone))
    }

    @Test
    fun `commence avant le debut de la nuit, il compte depuis son vrai debut`() {
        assertLongest(375, "2026-11-17T18:45" to "2026-11-18T01:00")
        assertLongest(121, "2026-11-17T17:00" to "2026-11-17T19:01")
    }

    @Test
    fun `fini au debut de la nuit ou commence a sa fin, c'est une sieste`() {
        val input = input(listOf("2026-11-17T17:00" to "2026-11-17T19:00", "2026-11-18T07:00" to "2026-11-18T09:00"))
        assertNull(journal(input))
        assertNull(trends(input))
    }

    @Test
    fun `une pause courte a cheval sur le debut de la nuit ne coupe pas le sommeil`() {
        assertLongest(240, "2026-11-17T18:00" to "2026-11-17T18:55", "2026-11-17T19:03" to "2026-11-17T22:00")
    }

    @Test
    fun `les totaux de la nuit et des siestes ne changent pas`() {
        val input = input(listOf("2026-11-17T20:00" to "2026-11-17T23:00", "2026-11-17T23:05" to "2026-11-18T02:05", "2026-11-18T05:00" to "2026-11-18T07:30"))
        val series = TrendCharts.compute(TrendChart.NIGHT_AND_NAPS, input).series.associate { it.key to it.values[17] }
        assertEquals(mapOf("night" to 480L, "naps" to 30L), series)
    }

    @Test
    fun `le resume de la nuit d'Aujourd'hui - une pause courte n'est pas un reveil, le total reste coupe a la nuit`() {
        val input = input(listOf("2026-11-17T20:00" to "2026-11-17T23:00", "2026-11-17T23:05" to "2026-11-18T02:05", "2026-11-18T05:00" to "2026-11-18T07:30"))
        val night = defaultNight.nightEndingOn(LocalDate.parse("2026-11-18"))
        val summary = NightSummary.of(night, night.to, events = emptyList(), sleeps = input.sleeps)
        assertEquals(listOf(480L, 1L, 365L), listOf(summary.sleepMinutes, summary.wakings.toLong(), summary.longestSleepMinutes))
    }

    @Test
    fun `sans sommeil la nuit, rien`() {
        val input = input(listOf("2026-11-17T13:00" to "2026-11-17T15:00"))
        assertNull(journal(input))
        assertNull(trends(input))
    }

    private fun assertLongest(minutes: Long, vararg sleeps: Pair<String, String>, night: NightRange = defaultNight) {
        val input = input(sleeps.toList(), night)
        assertEquals(JournalRecord(LocalDate.parse("2026-11-18"), minutes), journal(input))
        assertEquals(minutes.toDouble(), trends(input))
    }

    private fun journal(input: TrendInput) = JournalPeriod.month(input, YearMonth.of(2026, 11), JournalGroup.SLEEP, previous = input).longestNight

    private fun trends(input: TrendInput) =
        TrendCharts.compute(TrendChart.NIGHT_AND_NAPS, input).figures.single { it.key == "longestNightSleepMinutes" }.value

    /** Le mois de novembre 2026, avec ces sommeils (heures locales). */
    private fun input(sleeps: List<Pair<String, String>>, night: NightRange = defaultNight): TrendInput {
        val days = CalendarDays(zone).range(LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-30"))
        val entries = sleeps.map { (start, end) -> SleepLogEntry(isSleep = true, local(start).ms(), local(end).ms()) }
        return TrendInput(
            days = TrendDays(days, now, firstEntry = LocalDate.parse("2026-11-01")),
            now = now,
            events = emptyList(),
            sleeps = SleepIntervals.of(entries, now.ms()),
            wakeWindows = emptyList(),
            nightRange = night,
            medicationNames = emptyMap(),
        )
    }

    private fun local(time: String): Instant = LocalDateTime.parse(time).atZone(zone).toInstant()
}
