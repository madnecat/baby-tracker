package fr.candelaresi.serelina.ui.units

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive

class DoseTest {
    @Test
    fun s_ecrit_sans_zero_inutile() {
        assertEquals("2,5", Dose.of(2.5)?.text(","))
        assertEquals("1", Dose.of(1.0)?.text(","))
        assertEquals("0.125", Dose.of(0.125)?.text("."))
    }

    @Test
    fun se_tape_avec_une_virgule_ou_un_point() {
        assertEquals(Dose(2500), Dose.parse("2,5"))
        assertEquals(Dose(2500), Dose.parse("2.5"))
        assertNull(Dose.parse(""))
        assertNull(Dose.parse("0"))
    }

    @Test
    fun part_au_serveur_sans_erreur_d_arrondi() {
        assertEquals(JsonPrimitive(3), Dose(3000).toJson())
        assertEquals("0.3", (Dose(100).thousandths * 3).let(::Dose).toJson().content)
    }

    @Test
    fun refuse_ce_que_le_serveur_ne_garderait_pas() {
        assertTrue(Dose.fits("0,125"))
        assertFalse(Dose.fits("0,1255"))
        assertFalse(Dose.fits("100000"))
    }
}
