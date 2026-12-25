package fr.candelaresi.serelina.ui.journal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

private val Today = LocalDate(2026, 12, 24)

class JournalPlaceTest {
    @Test
    fun revenir_a_aujourd_hui_ne_fige_pas_la_date() {
        val yesterday = JournalPlace().moved(-1, Today)
        assertEquals(LocalDate(2026, 12, 23), yesterday.date)
        assertNull(yesterday.moved(1, Today).date)
    }

    @Test
    fun on_ne_depasse_jamais_aujourd_hui() {
        val month = JournalPlace(JournalZoom.Month, LocalDate(2026, 11, 30))
        assertTrue(month.hasNext(Today))
        assertNull(month.moved(1, Today).date)
        assertFalse(JournalPlace(JournalZoom.Month, LocalDate(2026, 12, 1)).hasNext(Today))
        // La même semaine qu'aujourd'hui, un lundi.
        assertFalse(JournalPlace(JournalZoom.Week, LocalDate(2026, 12, 21)).hasNext(Today))
        assertTrue(JournalPlace(JournalZoom.Day, LocalDate(2026, 12, 21)).hasNext(Today))
    }

    @Test
    fun la_semaine_garde_au_moins_un_type() {
        val one = JournalPlace(weekGroups = setOf(JournalGroup.Sleep))
        assertEquals(one, one.toggled(JournalGroup.Sleep))
        assertEquals(setOf(JournalGroup.Sleep, JournalGroup.Feeds), one.toggled(JournalGroup.Feeds).weekGroups)
    }

    @Test
    fun une_fonction_eteinte_ne_filtre_plus() {
        val place = JournalPlace(JournalZoom.Month, filter = JournalGroup.Outings, measure = JournalGroup.Sleep)
        val left = place.within(listOf(JournalGroup.Feeds, JournalGroup.Medication))
        assertNull(left.filter)
        assertEquals(JournalGroup.Feeds, left.measure)
        assertEquals(setOf(JournalGroup.Feeds), left.weekGroups)
        // La fiche d'un parent n'a que le jour.
        assertEquals(JournalZoom.Day, place.within(listOf(JournalGroup.Medication)).zoom)
    }
}
