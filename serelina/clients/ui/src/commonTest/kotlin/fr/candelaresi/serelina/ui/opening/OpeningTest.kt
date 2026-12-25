package fr.candelaresi.serelina.ui.opening

import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class OpeningTest {
    private val opening = Opening(starting = false)

    private fun TestScope.returnWith(answerAfter: Duration) {
        launch { opening.coverWhile(ThemeMode.Night) { delay(answerAfter) } }
        runCurrent()
    }

    private fun TestScope.after(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    @Test
    fun une_absence_est_longue_a_partir_de_30_minutes() {
        assertFalse(opening.isLong(29.minutes))
        assertTrue(opening.isLong(30.minutes))
        assertTrue(Opening.of(starting = false, testBuild = true).isLong(1.minutes))
    }

    @Test
    fun un_ancien_retour_n_eteint_pas_la_fleur_du_suivant() = runTest {
        returnWith(answerAfter = 1.seconds)
        after(900.milliseconds)
        returnWith(answerAfter = 5.seconds)
        after(1.seconds)
        assertTrue(opening.covered)
        after(COVERED_AT_MOST - 1.seconds)
        assertFalse(opening.covered)
        assertTrue(opening.updating)
    }

    @Test
    fun une_reponse_rapide_laisse_la_fleur_le_temps_de_se_voir() = runTest {
        returnWith(answerAfter = 100.milliseconds)
        assertEquals(ThemeMode.Night, opening.cover)
        after(COVERED_AT_LEAST - 1.milliseconds)
        assertTrue(opening.covered)
        after(1.milliseconds)
        assertNull(opening.cover)
        assertFalse(opening.updating)
    }

    @Test
    fun la_fleur_part_des_que_la_reponse_est_la() = runTest {
        returnWith(answerAfter = 1.seconds)
        after(999.milliseconds)
        assertTrue(opening.covered)
        after(1.milliseconds)
        assertFalse(opening.covered)
    }

    @Test
    fun un_reseau_lent_rend_l_ancien_ecran_et_le_dit() = runTest {
        returnWith(answerAfter = 5.seconds)
        after(COVERED_AT_MOST)
        assertNull(opening.cover)
        assertTrue(opening.updating)
        after(5.seconds - COVERED_AT_MOST)
        assertFalse(opening.updating)
    }

    @Test
    fun un_appui_fait_partir_la_fleur() = runTest {
        returnWith(answerAfter = 2.seconds)
        after(200.milliseconds)
        opening.skip()
        runCurrent()
        assertNull(opening.cover)
        assertTrue(opening.updating)
        after(1800.milliseconds)
        assertFalse(opening.updating)
    }

    @Test
    fun un_appui_ne_vaut_que_pour_cette_fois() = runTest {
        returnWith(answerAfter = 100.milliseconds)
        opening.skip()
        after(2.seconds)
        returnWith(answerAfter = 1.seconds)
        after(500.milliseconds)
        assertTrue(opening.covered)
        after(1.seconds)
        assertFalse(opening.covered)
    }

    @Test
    fun au_lancement_la_marque_attend_le_premier_ecran() {
        val launched = Opening(starting = true)
        assertTrue(launched.covered)
        launched.screenReady()
        assertFalse(launched.covered)
    }
}
