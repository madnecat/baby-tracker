package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.display.TodayCardsPreference
import fr.candelaresi.serelina.domain.today.TodayCard.FEVER
import fr.candelaresi.serelina.domain.today.TodayCard.FREEZER
import fr.candelaresi.serelina.domain.today.TodayCard.FREEZER_EXPIRING
import fr.candelaresi.serelina.domain.today.TodayCard.LAST_24H
import fr.candelaresi.serelina.domain.today.TodayCard.LAST_TIMES
import fr.candelaresi.serelina.domain.today.TodayCard.NEXT_SLEEP
import fr.candelaresi.serelina.domain.today.TodayCard.NIGHT_SUMMARY
import fr.candelaresi.serelina.domain.today.TodayCard.TIMERS
import fr.candelaresi.serelina.domain.today.TodayCard.UPCOMING
import kotlin.test.Test
import kotlin.test.assertEquals

class TodayLayoutTest {
    private val all = setOf(TIMERS, FEVER, NIGHT_SUMMARY, NEXT_SLEEP, FREEZER, LAST_24H, LAST_TIMES, UPCOMING)

    @Test
    fun `ordre automatique selon le moment, minuteurs et fievre toujours en tete`() {
        val auto = TodayCardsPreference.AUTOMATIC
        assertEquals(listOf(TIMERS, FEVER, NIGHT_SUMMARY, NEXT_SLEEP, FREEZER, LAST_24H, LAST_TIMES, UPCOMING), TodayLayout.order(all, DayMoment.MORNING, auto))
        assertEquals(listOf(TIMERS, FEVER, LAST_TIMES, NEXT_SLEEP, LAST_24H, UPCOMING, FREEZER, NIGHT_SUMMARY), TodayLayout.order(all, DayMoment.NIGHT, auto))
        assertEquals(listOf(NEXT_SLEEP, LAST_TIMES), TodayLayout.order(setOf(LAST_TIMES, NEXT_SLEEP), DayMoment.DAY, auto))
    }

    @Test
    fun `bloc de nuit - minuteurs et carte congelateur de l'aidant, rien d'autre`() {
        val auto = TodayCardsPreference.AUTOMATIC
        assertEquals(listOf(TIMERS, FREEZER), TodayLayout.order(all, DayMoment.NIGHT, auto, nightBlock = true))
        // Le rappel « poches qui périment » des parents attend le matin.
        assertEquals(emptyList(), TodayLayout.order(setOf(LAST_24H, FREEZER_EXPIRING), DayMoment.NIGHT, auto, nightBlock = true))
    }

    @Test
    fun `ordre fixe - rappels d'abord, puis les cartes choisies, puis les autres, les masquees disparaissent`() {
        val fixed = TodayCardsPreference(fixed = true, order = listOf(LAST_TIMES, NIGHT_SUMMARY), hidden = setOf(UPCOMING))
        assertEquals(listOf(TIMERS, FEVER, FREEZER, LAST_TIMES, NIGHT_SUMMARY, NEXT_SLEEP, LAST_24H), TodayLayout.order(all, DayMoment.MORNING, fixed))
        assertEquals(listOf(TIMERS, FEVER, FREEZER, LAST_TIMES, NIGHT_SUMMARY, NEXT_SLEEP, LAST_24H), TodayLayout.order(all, DayMoment.NIGHT, fixed))
    }
}
