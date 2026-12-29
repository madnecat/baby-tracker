package fr.candelaresi.serelina.ui.account

import fr.candelaresi.serelina.ui.platform.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals

class LegalPageTest {
    @Test
    fun la_page_s_ouvre_dans_la_langue_de_l_app() {
        assertEquals("https://serelina.candelaresi.fr/confidentialite?lang=en", LegalPage.Privacy.url(AppLanguage.English))
        assertEquals("https://serelina.candelaresi.fr/conditions?lang=fr#mentions", LegalPage.Notice.url(AppLanguage.French))
    }
}
