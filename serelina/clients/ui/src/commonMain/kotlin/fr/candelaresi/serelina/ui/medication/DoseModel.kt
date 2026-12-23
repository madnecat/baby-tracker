package fr.candelaresi.serelina.ui.medication

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.log.EntryDraft
import fr.candelaresi.serelina.ui.log.EntrySender
import fr.candelaresi.serelina.ui.log.Moment
import fr.candelaresi.serelina.ui.navigation.MedicationStep
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ce qu'est devenue une dose qu'on voulait noter. */
internal sealed interface DoseOutcome {
    val medicationId: String

    data class Saved(override val medicationId: String, val draftId: String) : DoseOutcome

    /** Rien n'est noté : une autre dose est trop proche, à montrer d'abord. */
    data class Warned(override val medicationId: String) : DoseOutcome
}

/** Une dose notée d'un appui sur « Donner », qu'on peut encore annuler. */
@Immutable
internal data class QuickDose(val medicationId: String, val eventId: String, val time: Instant)

/** Noter des doses. */
internal interface DoseForm : Sending<DoseOutcome> {
    /** Le médicament dont une dose est en route. */
    val medicationId: String?

    /** Les doses de « Donner » encore annulables, une par médicament. */
    val quick: List<QuickDose>

    /** « Donner » : la dose habituelle, maintenant. */
    fun give(medication: MedicationResponse)

    /** « Annuler », juste après « Donner ». */
    fun undo(dose: QuickDose)

    /** Note une dose remplie dans sa feuille. [warned] : on a déjà prévenu, et la personne a confirmé. */
    fun save(draft: EntryDraft, warned: Boolean)
}

/** Combien de temps « Annuler » reste après « Donner ». */
private val UNDO_FOR = 30.seconds

/**
 * Relit la fiche avant de noter : les deux parents ne donnent pas la même dose à une minute d'écart. Sans réseau, rien
 * n'est noté, et la feuille le dit ; [onUnseen] le dit si elle est déjà fermée.
 */
internal class DoseModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val medications: MedicationsModel,
    private val clock: () -> HouseholdClock,
    private val now: () -> Instant,
    private val undoFor: Duration = UNDO_FOR,
    private val onSaved: () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<DoseOutcome>(), DoseForm {
    private val sender = EntrySender(api, key, now)

    override var medicationId by mutableStateOf<String?>(null)
        private set
    override var quick by mutableStateOf(emptyList<QuickDose>())
        private set

    /**
     * La dose de « Donner » restée sans réponse : le même identifiant si on
     * réessaie aussitôt, pour ne pas la noter deux fois. Plus tard, c'est une autre dose : la relecture prévient si besoin.
     */
    private var unanswered: EntryDraft? = null

    override fun give(medication: MedicationResponse) {
        if (sending) return
        val draft = unanswered?.takeIf { it.medicationId == medication.id && sender.justTried(it.id) }
            ?: EntryDraft(Uuid.random().toString(), EventKind.Medication, Moment.Now, medicationId = medication.id)
        medicationId = medication.id
        send {
            save(medication.id, draft, warned = false) {
                quick = quick.filter { old -> old.medicationId != medication.id } + QuickDose(medication.id, it.id, it.start)
                forgetQuickLater(it.id)
            }.also { unanswered = draft.takeIf { _ -> it.problem == ApiProblem.Unreachable } }
        }
    }

    override fun save(draft: EntryDraft, warned: Boolean) {
        val id = draft.medicationId ?: return
        if (sending) return
        medicationId = id
        send { save(id, draft, warned) {} }
    }

    override fun undo(dose: QuickDose) {
        if (sending) return
        medicationId = dose.medicationId
        send {
            val problem = api.deleteEvent(key.householdId, dose.eventId).problem
            // Déjà supprimée ailleurs : c'est ce qu'on voulait.
            if (problem != null && problem.refusal != ErrorCode.NOT_FOUND) return@send ApiResult.Failure(problem)
            quick -= dose
            refresh()
            ApiResult.Success(DoseOutcome.Saved(dose.medicationId, dose.eventId))
        }
    }

    private suspend fun save(id: String, draft: EntryDraft, warned: Boolean, onDone: (EventResponse) -> Unit): ApiResult<DoseOutcome> {
        if (!warned) {
            val known = medications.fresh()
            known.problem?.let { return ApiResult.Failure(it) }
            val medication = known.value?.find { it.id == id } ?: return ApiResult.Failure(ApiProblem.Refused(ErrorCode.NOT_FOUND, 404))
            // Un essai d'avant est arrivé sans qu'on le sache : cette dose-là est la nôtre, le renvoi ne la doublera pas.
            val ours = sender.triedAt(draft.id)?.let { it in medication.doses } == true
            if (!ours && DoseRule.of(medication, clock()).warnsAt(draft.moment.at(now()))) return ApiResult.Success(DoseOutcome.Warned(id))
        }
        return when (val result = sender.send(draft)) {
            is ApiResult.Success -> {
                onDone(result.value)
                refresh()
                ApiResult.Success(DoseOutcome.Saved(id, draft.id))
            }
            is ApiResult.Failure -> result
        }
    }

    override fun unseen(result: ApiResult<DoseOutcome>) {
        val warned = (result as? ApiResult.Success)?.value as? DoseOutcome.Warned
        val panel = if (warned != null) Panel.Medication(MedicationStep.Warning, key.personId, warned.medicationId) else notSaved(Panel.Medications(key.personId), result)
        panel?.let(onUnseen)
    }

    /** La liste d'abord : le bouton touché attend jusqu'à ce qu'elle soit à jour. */
    private suspend fun refresh() {
        medications.fresh()
        onSaved()
    }

    private fun forgetQuickLater(eventId: String) = viewModelScope.launch {
        delay(undoFor)
        quick = quick.filter { it.eventId != eventId }
    }
}
