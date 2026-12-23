package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.provideLanguage
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OpenMailButtonTest {
    private val before = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(before)

    private fun ComposeUiTest.show(device: FakeDevice) = setContent {
        CompositionLocalProvider(provideLanguage("fr")) { SerelinaTheme { OpenMailButton(device) } }
    }

    @Test
    fun une_seule_messagerie_s_ouvre_directement() = runComposeUiTest {
        val device = FakeDevice(mailApps = listOf("Gmail"))
        show(device)
        onNodeWithText("Ouvrir la messagerie").performClick()
        assertEquals(listOf("Gmail"), device.openedMailApps)
    }

    @Test
    fun plusieurs_messageries_se_choisissent_puis_la_feuille_se_ferme() = runComposeUiTest {
        val device = FakeDevice(mailApps = listOf("Mail", "Gmail"))
        show(device)
        onNodeWithText("Ouvrir la messagerie").performClick()
        assertEquals(emptyList(), device.openedMailApps)
        onNodeWithText("Gmail").performClick()
        waitForIdle()
        assertEquals(listOf("Gmail"), device.openedMailApps)
        onNodeWithText("Gmail").assertDoesNotExist()
    }

    @Test
    fun sans_messagerie_pas_de_bouton() = runComposeUiTest {
        show(FakeDevice(mailApps = emptyList()))
        onNodeWithText("Ouvrir la messagerie").assertDoesNotExist()
    }
}
