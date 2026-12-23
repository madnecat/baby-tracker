package fr.candelaresi.serelina.ui.medication

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.MedicationStateResponse
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.live.LiveSocket
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.log.EntryDraft
import fr.candelaresi.serelina.ui.log.Moment
import fr.candelaresi.serelina.ui.navigation.MedicationStep
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.units.Dose
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString

private object NoSocket : LiveSocket {
    override suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit) = Unit
}

/** Un serveur qui retient les doses, comme le vrai. */
class DoseModelTest : ModelTest() {
    private val doses = mutableMapOf<String, Instant>()
    private var now = Instant.parse("2025-12-02T13:00:00.123456Z")
    private var offline = false
    private var answerLost = false

    private val medication get() = doses.values.sortedDescending().map { it.toString() }.let {
        MedicationResponse("p", "lea", "Paracetamol", "paracetamol", 2.5, "ml", 360, false, 4, MedicationStateResponse(true, null, it.size, null, it.firstOrNull(), it))
    }

    private var unseen: Panel? = null

    private val server = FakeServer { request ->
        if (offline) throw IOException("coupé")
        val id = request.url.encodedPath.substringAfterLast('/')
        when (request.method) {
            HttpMethod.Put -> {
                val sent = ApiJson.decodeFromString<PutEventRequest>((request.body as TextContent).text)
                val at = doses.getOrPut(id) { Instant.parse(sent.startedAt) }.toString()
                if (answerLost) throw IOException("coupé")
                json(ApiJson.encodeToString(EventResponse(id, "lea", "medication", at, at, "p", sent.details, null, at, at)))
            }
            HttpMethod.Delete -> {
                doses.remove(id)
                json("", HttpStatusCode.NoContent)
            }
            else -> json(ApiJson.encodeToString(listOf(medication)))
        }
    }
    private val api = SerelinaApi(server.client)
    private val key = PersonKey("foyer", "lea")
    private val medications = MedicationsModel(api, LiveUpdates(AccountSession(server.client), NoSocket), key)
    // Le temps des tests va très vite : « Annuler » n'y disparaît pas avant qu'on le touche.
    private val model = DoseModel(api, key, medications, { HouseholdClock(TimeZone.UTC) }, { now }, undoFor = Duration.INFINITE, onSaved = {}, onUnseen = { unseen = it })

    private suspend fun give() {
        model.give(medication)
        await { !model.sending }
    }

    @Test
    fun donner_note_la_dose_puis_annuler_la_retire() = runTest {
        give()
        assertEquals(1, doses.size)
        assertEquals(doses.keys.single(), model.quick.single().eventId)
        assertEquals(1, medications.list.value.value?.single()?.state?.dosesLast24h)
        model.undo(model.quick.single())
        await { !model.sending }
        assertEquals(0, doses.size)
        assertEquals(emptyList(), model.quick)
    }

    @Test
    fun la_dose_que_l_autre_parent_vient_de_noter_previent_d_abord() = runTest {
        val shown = medication
        doses["autre"] = now - 1.minutes
        model.give(shown)
        await { !model.sending }
        assertIs<DoseOutcome.Warned>(model.done)
        assertEquals(1, doses.size)
    }

    @Test
    fun une_reponse_perdue_ne_double_pas_la_dose() = runTest {
        answerLost = true
        give()
        assertEquals(ApiProblem.Unreachable, model.problem)
        answerLost = false
        now += 2.minutes
        give()
        assertIs<DoseOutcome.Saved>(model.done)
        assertEquals(1, doses.size)
    }

    @Test
    fun sans_reseau_rien_n_est_note() = runTest {
        offline = true
        give()
        assertEquals(ApiProblem.Unreachable, model.problem)
        assertEquals(emptyList(), model.quick)
    }

    @Test
    fun apres_l_avertissement_une_dose_deja_donnee_se_note() = runTest {
        doses["autre"] = now - 3.hours
        val draft = EntryDraft.dose("tardive", Moment.Ago(10), medication, Dose(2500))
        model.save(draft, warned = false)
        await { !model.sending }
        assertIs<DoseOutcome.Warned>(model.done)
        model.save(draft, warned = true)
        await { !model.sending }
        assertEquals(DoseOutcome.Saved("p", "tardive"), model.done)
        assertEquals(2, doses.size)
    }

    @Test
    fun des_heures_apres_une_reponse_perdue_donner_note_une_autre_dose() = runTest {
        answerLost = true
        give()
        answerLost = false
        now += 7.hours
        give()
        assertEquals(2, doses.size)
        assertEquals(now.toEpochMilliseconds(), doses.values.max().toEpochMilliseconds())
    }

    @Test
    fun un_echec_apres_la_fermeture_de_la_feuille_se_dit_ailleurs() = runTest {
        offline = true
        model.opened("liste")
        // Le faux serveur répond tout de suite : fermer avant d'envoyer revient à fermer pendant l'envoi.
        model.closed("liste")
        model.give(medication)
        await { !model.sending }
        assertEquals(Panel.NotSaved(Panel.Medications("lea"), unsure = true), unseen)
        model.opened("suivante")
        assertNull(model.problem)
    }

    @Test
    fun un_avertissement_apres_la_fermeture_s_ouvre_quand_meme() = runTest {
        val shown = medication
        doses["autre"] = now - 1.minutes
        model.opened("liste")
        // Le faux serveur répond tout de suite : fermer avant d'envoyer revient à fermer pendant l'envoi.
        model.closed("liste")
        model.give(shown)
        await { !model.sending }
        assertEquals(Panel.Medication(MedicationStep.Warning, "lea", "p"), unseen)
        assertNull(model.done)
    }
}
