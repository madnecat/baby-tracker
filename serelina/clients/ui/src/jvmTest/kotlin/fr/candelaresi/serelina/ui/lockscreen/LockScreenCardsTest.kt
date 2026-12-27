package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionWindowResponse
import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TodayResponse
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject

internal const val NOW = "2026-12-20T14:20:00Z"
internal val owner = LockScreenOwner("camille", "foyer", "lea", "Léa")

internal fun timer(id: String, type: String, startedAt: String, details: String = "{}", by: String? = "camille") =
    EventResponse(id, "lea", type, startedAt, null, null, ApiJson.decodeFromString(JsonObject.serializer(), details), by, startedAt, startedAt)

internal fun today(vararg timers: EventResponse, contractions: ContractionsLastHourCard? = null) =
    TodayResponse(NOW, "lea", "day", "day", emptyList(), timers.toList(), contractionsLastHour = contractions, quickEntry = QuickEntryResponse(emptyList()))

private val feed = timer("t", "breastfeeding", "2026-12-20T14:00:00Z", """{"currentSide":"left","sideSince":"2026-12-20T14:08:00Z","sides":{"left":0,"right":300}}""")
private val pausedFeed = timer("t", "breastfeeding", "2026-12-20T14:00:00Z", """{"currentSide":"left","sideSince":null,"sides":{"left":822,"right":300}}""")

class LockScreenCardsTest {
    private val language = Locale.getDefault()

    @BeforeTest
    fun french() = Locale.setDefault(Locale.FRENCH)

    @AfterTest
    fun restore() = Locale.setDefault(language)

    private fun cards(today: TodayResponse) = runBlocking { LockScreenCards(owner, serverAhead = 10.minutes).of(today) }
    private fun millis(instant: String) = Instant.parse(instant).toEpochMilliseconds()
    private fun LockScreenCard.presses() = buttons.map { LockScreenPress.decode(it.press)!! }

    @Test
    fun une_tetee_a_ses_trois_boutons_et_son_chrono_a_l_heure_du_telephone() {
        val card = cards(today(feed)).single().card
        assertEquals("Tétée · gauche", card.title)
        assertEquals("feeding", card.mark)
        assertEquals(listOf("Pause" to false, "Changer" to false, "Arrêter" to true), card.buttons.map { it.label to it.main })
        assertEquals(listOf("pause", "switchSide", "stop"), card.presses().map { it.action })
        assertEquals("right", card.presses()[1].side)
        // Cinq minutes déjà comptées à droite, et le téléphone retarde de dix.
        assertEquals(millis("2026-12-20T13:53:00Z"), card.zeroAt)
        assertNull(card.pausedTime)
    }

    @Test
    fun en_pause_on_reprend_ou_on_arrete() {
        val card = cards(today(pausedFeed)).single().card
        assertEquals("Tétée en pause", card.title)
        assertEquals("18:42", card.pausedTime)
        assertEquals(listOf("Reprendre" to true, "Arrêter" to false), card.buttons.map { it.label to it.main })
    }

    @Test
    fun les_autres_minuteurs_n_ont_qu_un_bouton() {
        val cards = cards(today(timer("s", "sleep", NOW), timer("o", "outing", NOW))).map { it.card }
        assertEquals(listOf("Sommeil", "Sortie"), cards.map { it.title })
        assertEquals(listOf(listOf("Réveil"), listOf("Terminer")), cards.map { card -> card.buttons.map { it.label } })
    }

    @Test
    fun un_minuteur_lance_par_quelqu_un_d_autre_ne_s_affiche_pas() =
        assertEquals(emptyList(), cards(today(timer("s", "sleep", NOW, by = "thomas"), timer("o", "outing", NOW, by = null))))

    @Test
    fun une_contraction_en_cours_ouvre_la_carte_si_elle_est_de_ce_compte() {
        val mine = cards(today(timer("c", "contraction", NOW))).single()
        assertTrue(mine.opens)
        assertEquals("Contraction en cours", mine.card.title)
        assertEquals("Terminée", mine.card.buttons.single().label)
        assertFalse(cards(today(timer("c", "contraction", NOW, by = "thomas"))).single().opens)
    }

    @Test
    fun entre_deux_contractions_la_carte_donne_les_moyennes_et_le_bouton() {
        val wanted = cards(today(contractions = lastHour(endedAt = "2026-12-20T14:18:00Z"))).single()
        assertFalse(wanted.opens)
        val card = wanted.card
        assertEquals("Dernière contraction il y a", card.title)
        assertEquals("écart moyen 5 min 30 · 1 min", card.note?.replace('\u00A0', ' '))
        assertEquals(millis("2026-12-20T14:08:00Z"), card.zeroAt)
        assertEquals(millis("2026-12-20T15:08:00Z"), card.staleAt)
        assertEquals("Contraction", card.buttons.single().label)
        assertEquals(LockScreenPress.START, card.presses().single().action)
    }

    @Test
    fun une_heure_apres_la_derniere_la_serie_est_finie() =
        assertEquals(emptyList(), cards(today(contractions = lastHour(endedAt = "2026-12-20T13:20:00Z"))))

    private fun lastHour(endedAt: String) = ContractionsLastHourCard(
        ContractionWindowResponse(60, 10, meanGapSeconds = 331, meanDurationSeconds = 61),
        last = ContractionResponse("c", "2026-12-20T13:10:00Z", endedAt, 60),
    )
}
