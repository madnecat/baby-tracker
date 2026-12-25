package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.contract.FeverCard
import fr.candelaresi.serelina.contract.LastTimesCard
import fr.candelaresi.serelina.contract.NextSleepCard
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.components.placeInColumns
import kotlin.test.Test
import kotlin.test.assertEquals

private val sleep = NextSleepCard("unknown", confidence = "low", personal = false, samples = 0, phase = 1)
private val fever = FeverCard(384, "2026-12-20T13:00:00Z")

private fun today(vararg cards: String, fever: FeverCard? = null) = TodayResponse(
    "2026-12-20T14:00:00Z", "p", "day", "day", cards.toList(), nextSleep = sleep, fever = fever, lastTimes = LastTimesCard(),
    quickEntry = QuickEntryResponse(emptyList()),
)

class TodayCardTest {
    @Test
    fun une_carte_inconnue_vide_ou_sans_donnees_ne_se_montre_pas() {
        assertEquals(listOf(TodayCard.NextSleep), TodayCard.shownIn(today("nouvelle", "fever", "nextSleep", "lastTimes")))
    }

    @Test
    fun une_carte_qui_part_reste_a_sa_place_le_temps_de_se_refermer() {
        val before = emptyList<ShownCard>().updatedWith(today("fever", "nextSleep", fever = fever))
        assertEquals(listOf(false, false), before.map { it.entering })

        val leaving = before.updatedWith(today("nextSleep"))
        assertEquals(listOf(TodayCard.Temperature to false, TodayCard.NextSleep to true), leaving.map { it.card to it.visible })
        assertEquals(fever, leaving.first().today.fever)

        assertEquals(listOf(TodayCard.NextSleep), leaving.updatedWith(today("nextSleep")).map { it.card })
    }

    @Test
    fun une_carte_qui_arrive_s_ouvre() {
        val before = emptyList<ShownCard>().updatedWith(today("nextSleep"))
        val after = before.updatedWith(today("fever", "nextSleep", fever = fever))
        assertEquals(listOf(true, false), after.map { it.entering })
    }

    @Test
    fun les_cartes_vont_dans_la_colonne_la_plus_courte() {
        val places = placeInColumns(listOf(100, 200, 50, 80, 10), columns = 3)
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 2 to 50, 0 to 100), places.places)
        assertEquals(listOf(110, 200, 130), places.heights)
    }

    @Test
    fun une_carte_absente_de_l_ordre_choisi_vient_a_la_fin() {
        assertEquals(
            listOf(EditableCard.Upcoming, EditableCard.Last24h, EditableCard.NightSummary, EditableCard.NextSleep, EditableCard.LastTimes),
            EditableCard.ordered(listOf("upcoming", "last24h", "inconnue")),
        )
    }
}
