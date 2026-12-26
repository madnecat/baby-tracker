package fr.candelaresi.serelina.ui.settings

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.me
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.MemorySettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.units.Units
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class AccountPreferencesTest : ModelTest() {
    private val settings = MemorySettings()
    private val changes = mutableListOf<UpdateMeRequest>()

    /** Le compte, tel que le serveur le garde. */
    private var account: MeResponse = me().copy(theme = "dark")

    /** Avant de répondre à un changement. */
    private var beforeAnswer: suspend () -> Unit = {}

    private val server = FakeServer("jeton") { request ->
        when (request.method) {
            HttpMethod.Patch -> {
                val change = ApiJson.decodeFromString<UpdateMeRequest>((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
                changes += change
                beforeAnswer()
                account = account.copy(theme = change.theme ?: account.theme, units = change.units ?: account.units, language = change.language ?: account.language)
                json(ApiJson.encodeToString(account))
            }
            HttpMethod.Get -> json(ApiJson.encodeToString(account))
            else -> json("", HttpStatusCode.NoContent)
        }
    }

    private fun signedIn(test: suspend (AccountPreferences, AccountSession) -> Unit) = runTest {
        val scope = CoroutineScope(Dispatchers.Main)
        val session = AccountSession(server.client)
        val preferences = AccountPreferences(session, settings, scope)
        session.refresh()
        await { session.state.value is SessionState.SignedIn }
        test(preferences, session)
        scope.cancel()
    }

    @Test
    fun les_choix_du_compte_remplacent_ceux_de_l_appareil() {
        settings.write(SettingKeys.LANGUAGE, "en")
        signedIn { preferences, _ ->
            assertEquals(AppLanguage.French, preferences.language)
            assertEquals(ThemeChoice.Dark, preferences.theme)
            assertEquals("dark", settings.read(SettingKeys.THEME))
        }
    }

    @Test
    fun un_choix_s_applique_sans_attendre_le_serveur() = signedIn { preferences, _ ->
        val answered = CompletableDeferred<Unit>()
        beforeAnswer = { answered.await() }
        preferences.choose(Units.Imperial)
        assertEquals(Units.Imperial, preferences.units)
        answered.complete(Unit)
        await { account.units == "imperial" }
        assertEquals(Units.Imperial, preferences.units)
        assertNull(preferences.problem)
    }

    @Test
    fun un_choix_refuse_revient_en_arriere_et_le_dit() = signedIn { preferences, _ ->
        beforeAnswer = { throw IOException("coupé") }
        preferences.choose(ThemeChoice.Light)
        await { preferences.problem != null }
        assertEquals(ThemeChoice.Dark, preferences.theme)
        assertEquals("dark", settings.read(SettingKeys.THEME))
        preferences.opened()
        assertNull(preferences.problem)
    }

    @Test
    fun choisir_pendant_un_envoi_garde_tous_les_choix() = signedIn { preferences, _ ->
        val answered = CompletableDeferred<Unit>()
        beforeAnswer = { answered.await() }
        preferences.choose(ThemeChoice.Light)
        preferences.choose(Units.Imperial)
        preferences.choose(ThemeChoice.Auto)
        assertEquals(1, changes.size)
        answered.complete(Unit)
        await { changes.size == 2 && account.theme == "auto" }
        assertEquals(ThemeChoice.Auto, preferences.theme)
        assertEquals(Units.Imperial, preferences.units)
        assertEquals("imperial", account.units)
    }

    @Test
    fun se_deconnecter_garde_la_langue_mais_pas_le_theme() = signedIn { preferences, session ->
        session.logout()
        await { session.state.value == SessionState.SignedOut }
        await { preferences.theme == ThemeChoice.Auto }
        assertEquals(AppLanguage.French, preferences.language)
    }

    /** Un réseau lent : la réponse arrive une fois déconnecté. */
    @Test
    fun une_reponse_en_retard_ne_reconnecte_pas() = signedIn { preferences, session ->
        val answered = CompletableDeferred<Unit>()
        beforeAnswer = { answered.await() }
        preferences.choose(ThemeChoice.Light)
        session.logout()
        await { session.state.value == SessionState.SignedOut }
        answered.complete(Unit)
        await { account.theme == "light" }
        assertEquals(SessionState.SignedOut, session.state.value)
        assertEquals(ThemeChoice.Auto, preferences.theme)
    }

    @Test
    fun sans_compte_la_langue_reste_sur_l_appareil() = runTest {
        val scope = CoroutineScope(Dispatchers.Main)
        val signedOut = FakeServer { error("rien ne doit partir") }
        val preferences = AccountPreferences(AccountSession(signedOut.client), settings, scope)
        assertNull(preferences.language)
        preferences.choose(AppLanguage.English)
        assertEquals("en", assertNotNull(settings.read(SettingKeys.LANGUAGE)))
        scope.cancel()
    }
}
