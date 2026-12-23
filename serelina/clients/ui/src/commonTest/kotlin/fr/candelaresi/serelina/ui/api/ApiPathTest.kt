package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ApiPathTest {
    @Test
    fun un_chemin_se_remplit_dans_l_ordre_et_encode_ses_valeurs() {
        assertEquals("/v1/households/h/persons/a%2Fb", ApiPaths.HOUSEHOLD_PERSON.with("h", "a/b"))
        assertFailsWith<NoSuchElementException> { ApiPaths.HOUSEHOLD_PERSON.with("h") }
        assertFailsWith<IllegalArgumentException> { ApiPaths.HOUSEHOLD.with("h", "p") }
    }
}
