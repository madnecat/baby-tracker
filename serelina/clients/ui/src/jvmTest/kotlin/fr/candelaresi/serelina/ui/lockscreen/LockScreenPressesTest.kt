package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.api.MemoryTokenStore
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.unauthenticated
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.MemorySettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.io.IOException

class LockScreenPressesTest {
    private val screen = FakeLockScreen()
    private val settings = MemorySettings()
    private val tokens = MemoryTokenStore("jeton")
    private val sent = mutableListOf<String>()
    private var running = listOf<EventResponse>()
    private var failures = 0
    private var refusal: String? = null
    private var onSent = {}

    private val presses = LockScreenPresses(
        AppPlatform("https://api.example.test", testBuild = true, clientName = null, tokens, settings, FakeDevice(), lockScreen = screen) {
            HttpClient(
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("/today")) return@MockEngine json(ApiJson.encodeToString(today(*running.toTypedArray())))
                    sent += "${request.method.value} ${request.url.encodedPath.substringAfter("/events/")} ${(request.body as TextContent).text}"
                    onSent()
                    if (failures-- > 0) throw IOException("pas de réseau")
                    when (refusal) {
                        null -> json(ApiJson.encodeToString(sleep))
                        "UNAUTHENTICATED" -> unauthenticated()
                        else -> error(HttpStatusCode.Conflict, refusal!!)
                    }
                },
            )
        },
    )

    private val sleep = timer("s", "sleep", NOW)
    private val id = cardId("lea", "s")

    /** Ouvre la carte du sommeil, puis touche « Réveil ». */
    private fun wake() = runBlocking {
        LockScreenSync(screen, settings).show("lea", Instant.parse(NOW), LockScreenCards(owner, Duration.ZERO).of(today(sleep)))
        presses.handle(screen.cards.getValue(id).buttons.single().press)
    }

    @Test
    fun arreter_previent_le_serveur_puis_ferme_la_carte() {
        wake()
        assertTrue(sent.single().startsWith("""POST s/timer {"action":"stop","at":"""), sent.single())
        assertEquals(emptyList(), screen.shown())
    }

    @Test
    fun un_minuteur_deja_arrete_ailleurs_ferme_la_carte() {
        refusal = "TIMER_NOT_RUNNING"
        wake()
        assertEquals(emptyList(), screen.shown())
        assertEquals(emptyMap(), screen.warnings)
    }

    @Test
    fun une_coupure_passagere_ne_se_voit_pas_et_garde_l_heure_de_l_appui() {
        failures = 1
        wake()
        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
        assertEquals(emptyList(), screen.shown())
    }

    @Test
    fun sans_reseau_la_carte_reste_et_le_dit() {
        failures = 10
        running = listOf(sleep)
        wake()
        assertEquals(listOf(id), screen.shown())
        assertNotNull(screen.warnings[id])
    }

    @Test
    fun session_fermee_plus_aucune_carte_mais_le_jeton_reste_a_l_app() {
        refusal = "UNAUTHENTICATED"
        wake()
        assertEquals(emptyList(), screen.shown())
        assertEquals("jeton", tokens.token)
    }

    @Test
    fun deconnecte_pendant_l_appui_aucune_carte_ne_revient() {
        running = listOf(sleep)
        onSent = {
            tokens.token = null
            LockScreenSync(screen, settings).clear()
        }
        wake()
        assertEquals(emptyList(), screen.shown())
    }
}
