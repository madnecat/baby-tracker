package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.time.isRegion
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException

class SettingsModelsTest : ModelTest() {
    private fun password(server: FakeServer) = PasswordModel(SerelinaApi(server.client)).apply {
        current.setTextAndPlaceCursorAtEnd("ancien mot de passe")
        new.state.setTextAndPlaceCursorAtEnd("nouveau mot de passe")
    }

    @Test
    fun un_mot_de_passe_change_ne_reste_pas_dans_les_champs() = runTest {
        val model = password(FakeServer { respond("", HttpStatusCode.NoContent) })
        model.save()
        await { !model.sending }
        assertNotNull(model.done)
        assertTrue(model.current.text.isEmpty())
        assertTrue(model.new.state.text.isEmpty())
    }

    @Test
    fun un_mauvais_mot_de_passe_garde_la_saisie() = runTest {
        val model = password(FakeServer { error(HttpStatusCode.UnprocessableEntity, "CURRENT_PASSWORD_WRONG") })
        model.save()
        await { !model.sending }
        assertEquals(ErrorCode.CURRENT_PASSWORD_WRONG, model.problem.refusal)
        assertEquals("nouveau mot de passe", model.new.state.text.toString())
    }

    @Test
    fun un_nouveau_mot_de_passe_trop_court_n_envoie_rien() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.NoContent) }
        val model = password(server)
        model.new.state.setTextAndPlaceCursorAtEnd("court")
        model.save()
        assertTrue(model.new.triedTooShort)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun le_fichier_exporte_porte_la_date_et_son_format() = runTest {
        val content = byteArrayOf(1, 2, 3)
        val server = FakeServer { respond(content) }
        val model = HouseholdExportModel(SerelinaApi(server.client), "foyer") { LocalDate(2025, 12, 2) }
        model.export(ExportFormat.Csv)
        await { !model.sending }
        val file = assertNotNull(model.done)
        assertEquals("serelina-2025-12-02.zip", file.name)
        assertContentEquals(content, file.content)
        assertTrue("foyer" in server.requests.single().url.toString())
    }

    @Test
    fun une_feuille_rouverte_recoit_l_export_en_cours() = runTest {
        val ready = CompletableDeferred<Unit>()
        val server = FakeServer {
            ready.await()
            respond(byteArrayOf(1))
        }
        val model = HouseholdExportModel(SerelinaApi(server.client), "foyer") { LocalDate(2025, 12, 2) }
        model.opened("première")
        model.export(ExportFormat.Json)
        model.closed("première")
        model.opened("seconde")
        ready.complete(Unit)
        await { !model.sending }
        assertEquals("serelina-2025-12-02.json", model.done?.name)
    }

    @Test
    fun une_plage_refusee_ne_relit_rien_et_le_dit_une_fois_l_ecran_quitte() = runTest {
        var saved = false
        var unseen = false
        val left = CompletableDeferred<Unit>()
        val server = FakeServer {
            left.await()
            error(HttpStatusCode.Forbidden, "FORBIDDEN")
        }
        val model = HouseholdFormModel(SerelinaApi(server.client), "foyer", { saved = true }) { unseen = true }
        model.opened("plage")
        model.change(UpdateHouseholdRequest(nightStart = "20:00"))
        model.closed("plage")
        left.complete(Unit)
        await { !model.sending }
        assertFalse(saved)
        assertTrue(unseen)
    }

    @Test
    fun la_version_du_serveur_manque_sans_reseau() = runTest {
        val offline = ServerVersionModel(SerelinaApi(FakeServer { throw IOException("coupé") }.client))
        awaitIdle(offline, loops = 0)
        assertNull(offline.version)

        val online = ServerVersionModel(SerelinaApi(FakeServer { json("""{"version":"0.29.0","serverNow":"2025-12-02T10:00:00Z"}""") }.client))
        awaitIdle(online, loops = 0)
        assertEquals("0.29.0", online.version)
    }

    @Test
    fun un_fuseau_technique_ne_se_propose_pas() {
        assertTrue(isRegion("Europe/Paris"))
        listOf("UTC", "Etc/GMT+2", "SystemV/EST5").forEach { assertFalse(isRegion(it), it) }
    }

    @Test
    fun l_e_mail_est_deja_commence() {
        assertEquals("mailto:$CONTACT_EMAIL?subject=Un%20souci&body=1%0A2%20%26%203", mailTo("Un souci", "1\n2 & 3"))
        assertEquals("mailto:$CONTACT_EMAIL?subject=Question", mailTo("Question"))
    }
}
