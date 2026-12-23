package fr.candelaresi.serelina.ui.showcase

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.MedicationStateResponse
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.doseAmount
import fr.candelaresi.serelina.ui.event.doseUnit
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.freezer.BagForm
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.log.EntryDraft
import fr.candelaresi.serelina.ui.log.EntryForm
import fr.candelaresi.serelina.ui.log.LogSession
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.medication.DoseForm
import fr.candelaresi.serelina.ui.medication.DoseOutcome
import fr.candelaresi.serelina.ui.medication.DoseRule
import fr.candelaresi.serelina.ui.medication.doses
import fr.candelaresi.serelina.ui.medication.MedicationCardForm
import fr.candelaresi.serelina.ui.medication.MedicationList
import fr.candelaresi.serelina.ui.medication.QuickDose
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.today.TodayState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Les feuilles de saisie de la page de démonstration : rien ne part au serveur, mais les médicaments retiennent leurs doses. */
@Composable
internal fun rememberSampleLog(person: MePerson, today: TodayState, clock: HouseholdClock, onTimer: (EventResponse) -> Unit): LogSession {
    val medications = remember(person.id, clock) { SampleMedications(person, clock) }
    val currentOnTimer by rememberUpdatedState(onTimer)
    val entries = remember(person.id, clock) { SampleEntries(person.id, clock) { currentOnTimer(it) } }
    val bags = remember { SampleBags() }
    return LogSession(person, today, onRetryToday = {}, entries, medications, medications.doseForm, medications.cardForm, bags)
}

private class SampleEntries(private val personId: String, private val clock: HouseholdClock, private val onTimer: (EventResponse) -> Unit) :
    SampleSending<EventResponse>(), EntryForm {
    override fun save(draft: EntryDraft) {
        val start = draft.moment.at(clock.now())
        val timer = draft.kind in Timers
        val event = if (draft.kind == EventKind.Breastfeeding) sampleFeed(draft.id, personId, start, Side.of((draft.details["firstSide"] as? JsonPrimitive)?.content) ?: Side.Left)
        else sampleEvent(draft.id, personId, draft.kind.code, start, start.takeUnless { timer }, details = draft.details)
        if (timer) onTimer(event)
        done = event
    }

    override fun describe(eventId: String, details: JsonObject) {
        done = sampleEvent(eventId, personId, EventKind.Breastfeeding.code, clock.now(), clock.now(), details = details)
    }
}

private val Timers = setOf(EventKind.Breastfeeding, EventKind.Sleep, EventKind.Outing, EventKind.TummyTime, EventKind.Contraction)

private class SampleBags : SampleSending<FreezerBagResponse>(), BagForm {
    override fun save(bag: CreateFreezerBagRequest) {
        done = FreezerBagResponse("${bag.reference}", bag.reference ?: 1, bag.quantityMl, bag.frozenOn.orEmpty(), bag.expiresOn.orEmpty(), "frozen", notes = bag.notes)
    }
}

/** Les fiches des planches H2.13 : une à donner, une possible, une trop tôt, une à la demande. */
private class SampleMedications(private val person: MePerson, private val clock: HouseholdClock) : MedicationList {
    override val list = MutableStateFlow(Resource(initial()))
    private val shown get() = list.value.value.orEmpty()

    override fun reload() = Unit

    private fun initial(): List<MedicationResponse> = if (person.isChild) listOf(
        card("vitamin_d", "Vitamine D", "vitamin_d", 3.0, "drop", daily = true),
        card("paracetamol", "Paracétamol", "paracetamol", 2.5, "ml", interval = 360, max = 4).given(7.hours),
        card("ibuprofen", "Ibuprofène", "ibuprofen", 2.5, "ml", interval = 360, max = 3).given(191.minutes),
        card("drops", "Sérum anti-coliques", null, null, "drop"),
    ) else listOf(
        card("paracetamol", "Paracétamol", "paracetamol", 1.0, "g", interval = 360).given(15.minutes),
        card("iron", "Fer", "iron", 1.0, "tablet", daily = true),
    )

    private fun card(id: String, name: String, preset: String?, amount: Double?, unit: String, interval: Int? = null, daily: Boolean = false, max: Int? = null) =
        MedicationResponse(id, person.id, name, preset, amount, unit, interval, daily, max, MedicationStateResponse(true, dosesLast24h = 0))

    private fun MedicationResponse.given(ago: Duration) = withDoses(listOf(clock.now() - ago))

    private fun MedicationResponse.withDoses(times: List<Instant>) = times.sortedDescending().map { it.toString() }.let {
        copy(state = state.copy(dosesLast24h = it.size, lastGivenAt = it.firstOrNull(), recentDoseTimes = it))
    }

    private fun change(id: String, change: (MedicationResponse) -> MedicationResponse) {
        list.value = Resource(shown.map { if (it.id == id) change(it) else it })
    }

    val doseForm: DoseForm = object : SampleSending<DoseOutcome>(), DoseForm {
        override val medicationId: String? = null
        override var quick by mutableStateOf<QuickDose?>(null)
            private set

        override fun give(medication: MedicationResponse) {
            val now = clock.now()
            quick = QuickDose(medication.id, "quick", now)
            change(medication.id) { it.withDoses(it.doses + now) }
        }

        override fun undo() {
            val dose = quick ?: return
            quick = null
            change(dose.medicationId) { it.withDoses(it.doses - dose.time) }
        }

        override fun save(draft: EntryDraft, warned: Boolean) {
            val medication = shown.find { it.id == draft.medicationId } ?: return
            val time = draft.moment.at(clock.now())
            if (!warned && DoseRule.of(medication, clock).warningAt(time) != null) {
                done = DoseOutcome.Warned(medication.id)
                return
            }
            change(medication.id) { it.withDoses(it.doses + time) }
            done = DoseOutcome.Saved(medication.id, draft.id)
        }
    }

    val cardForm: MedicationCardForm = object : SampleSending<Unit>(), MedicationCardForm {
        override fun save(medicationId: String?, card: MedicationRequest) {
            val name = card.name ?: card.presetKey.orEmpty()
            if (medicationId == null) list.value = Resource(shown + card(name, name, card.presetKey, card.doseAmount, card.doseUnit.orEmpty(), card.intervalMinutes, card.daily, card.maxDosesPer24h))
            else change(medicationId) {
                it.copy(name = card.name ?: it.name, doseAmount = card.doseAmount, doseUnit = card.doseUnit, intervalMinutes = card.intervalMinutes, daily = card.daily, maxDosesPer24h = card.maxDosesPer24h)
            }
            done = Unit
        }

        override fun remove(medicationId: String) {
            list.value = Resource(shown.filter { it.id != medicationId })
            done = Unit
        }
    }
}
