package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.child.LocalChildSex
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.Owner
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.tenthsC
import fr.candelaresi.serelina.ui.event.volumeMl
import fr.candelaresi.serelina.ui.freezer.BagFrozenSheet
import fr.candelaresi.serelina.ui.freezer.FreezeBagSheet
import fr.candelaresi.serelina.ui.hasTabs
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.log.BottleSheet
import fr.candelaresi.serelina.ui.log.Diaper
import fr.candelaresi.serelina.ui.log.DiaperSheet
import fr.candelaresi.serelina.ui.log.FeedEndSheet
import fr.candelaresi.serelina.ui.log.FeedSheet
import fr.candelaresi.serelina.ui.log.LogDoors
import fr.candelaresi.serelina.ui.log.LogSheet
import fr.candelaresi.serelina.ui.log.TemperatureSheet
import fr.candelaresi.serelina.ui.log.TimerBusy
import fr.candelaresi.serelina.ui.log.TimerSheet
import fr.candelaresi.serelina.ui.log.preventStarting
import fr.candelaresi.serelina.ui.medication.Dose
import fr.candelaresi.serelina.ui.medication.DoseRule
import fr.candelaresi.serelina.ui.medication.DoseSheet
import fr.candelaresi.serelina.ui.medication.LateDoseSheet
import fr.candelaresi.serelina.ui.medication.MedicationCardSheet
import fr.candelaresi.serelina.ui.medication.MedicationDoors
import fr.candelaresi.serelina.ui.medication.MedicationListSheet
import fr.candelaresi.serelina.ui.medication.RemoveMedicationSheet
import fr.candelaresi.serelina.ui.medication.WarningSheet
import fr.candelaresi.serelina.ui.medication.shownName
import fr.candelaresi.serelina.ui.navigation.MedicationStep
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.bag_saved
import fr.candelaresi.serelina.ui.resources.card_add
import fr.candelaresi.serelina.ui.resources.card_title
import fr.candelaresi.serelina.ui.resources.feed_end
import fr.candelaresi.serelina.ui.resources.late_dose
import fr.candelaresi.serelina.ui.resources.log_freeze
import fr.candelaresi.serelina.ui.resources.medications
import fr.candelaresi.serelina.ui.resources.remove_title
import fr.candelaresi.serelina.ui.resources.warning_just_given
import fr.candelaresi.serelina.ui.resources.warning_too_soon
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/**
 * Les feuilles de saisie : leur titre, pour qui, et leur contenu. [session] : la personne pour qui l'on note, choisie en
 * tête de « Noter ».
 */
internal class LogPanels(private val navigator: Navigator, private val data: MainData, private val actions: MainActions) {
    private val session get() = data.log
    private val person get() = session.person

    @Composable
    fun title(panel: Panel): String = when (panel) {
        is Panel.Entry -> stringResource(panel.kind.label)
        is Panel.FeedEnd -> stringResource(Res.string.feed_end)
        is Panel.Medications -> stringResource(Res.string.medications)
        is Panel.Medication -> medicationTitle(panel)
        Panel.FreezeBag -> stringResource(Res.string.log_freeze)
        is Panel.BagFrozen -> stringResource(Res.string.bag_saved, panel.reference)
        else -> stringResource(Res.string.action_log)
    }

    @Composable
    private fun medicationTitle(panel: Panel.Medication): String {
        val medication = medicationOf(panel)
        val name = medication?.shownName.orEmpty()
        return when (panel.step) {
            MedicationStep.Dose -> name
            MedicationStep.LateDose -> stringResource(Res.string.late_dose)
            MedicationStep.Card -> if (panel.medicationId == null) stringResource(Res.string.card_add) else stringResource(Res.string.card_title, name)
            MedicationStep.Remove -> stringResource(Res.string.remove_title, name)
            MedicationStep.Warning -> stringResource(
                if (medication != null && DoseRule.of(medication, data.clock).onDemand) Res.string.warning_just_given else Res.string.warning_too_soon,
            )
        }
    }

    @Composable
    fun owner(panel: Panel): Owner? = when (panel) {
        // Le choix de la personne est en tête de la feuille. Seul dans le foyer, il n'y a rien à choisir.
        is Panel.Log -> if (data.people.all.size > 1) null else Owner.Person(shownPerson(person))
        Panel.FreezeBag, is Panel.BagFrozen -> Owner.Household
        else -> Owner.Person(shownPerson(person))
    }

    @Composable
    fun Content(panel: Panel, close: () -> Unit) = CompositionLocalProvider(LocalChildSex provides person.childSex) {
        when (panel) {
            is Panel.Log -> LogSheet(data.people.all, session, doors(close))
            is Panel.Entry -> Entry(panel.kind, close)
            is Panel.FeedEnd -> FeedEndSheet(panel.eventId, panel.leftSeconds.seconds, panel.rightSeconds.seconds, session.entries, close)
            is Panel.Medications -> MedicationListSheet(session.medications, session.doses, data.hasTabs, MedicationDoors(::openMedication))
            is Panel.Medication -> Medication(panel, close)
            Panel.FreezeBag -> FreezeBag()
            is Panel.BagFrozen -> BagFrozenSheet(
                panel.reference,
                panel.quantityMl,
                LocalDate.parse(panel.expiresOn),
                onAnother = { navigator.openPanel(Panel.FreezeBag) },
                close,
            )
            else -> Unit
        }
    }

    private fun doors(close: () -> Unit) = LogDoors(
        onPerson = { navigator.openPanel(Panel.Log(it.id)) },
        onEntry = { navigator.openPanel(Panel.Entry(it, person.id)) },
        onMedications = { navigator.openPanel(Panel.Medications(person.id)) },
        onTimers = { showTimers(close) },
        onFreeze = if (data.hasTabs) ({ navigator.openPanel(Panel.FreezeBag) }) else null,
        onBirth = if (data.hasTabs) {
            {
                // « La naissance » porte sur la personne affichée.
                actions.onPerson(person)
                navigator.openPanel(Panel.Birth)
            }
        } else null,
        onAddChild = if (data.hasTabs) {
            {
                close()
                actions.noChild.onAddChild()
            }
        } else null,
    )

    /** Le minuteur qui tourne est sur Aujourd'hui de cette personne : y aller. */
    private fun showTimers(close: () -> Unit) {
        actions.onPerson(person)
        navigator.showToday()
        close()
    }

    @Composable
    private fun Entry(kind: EventKind, close: () -> Unit) {
        val today = session.today.today ?: return NothingYet(session.today.problem, session.onRetryToday)
        val quick = today.quickEntry
        val entries = session.entries
        when (kind) {
            EventKind.Bottle -> {
                val last = today.lastTimes?.bottle ?: today.night?.lastFeed?.takeIf { it.kind == EventKind.Bottle }
                BottleSheet(quick.lastBottleMl, last?.takeIf { it.volumeMl == quick.lastBottleMl }, entries, close)
            }
            EventKind.Diaper -> DiaperSheet(entries, close)
            EventKind.Temperature -> {
                val last = today.fever?.takeIf { it.tenthsC == quick.lastTemperatureTenthsC }
                TemperatureSheet(quick.lastTemperatureTenthsC, last?.let { Instant.parse(it.measuredAt) }, entries, close)
            }
            EventKind.Medication -> Unit
            EventKind.Breastfeeding, EventKind.Sleep, EventKind.Outing, EventKind.TummyTime, EventKind.Contraction -> Timer(kind, today, close)
        }
    }

    @Composable
    private fun Timer(kind: EventKind, today: TodayResponse, close: () -> Unit) {
        // Jugé à l'ouverture, et de nouveau après un refus : le minuteur qu'on démarre ici ne doit pas se gêner lui-même.
        val refused = session.entries.problem.refusal == ErrorCode.TIMER_LIMIT_REACHED
        val busy = remember(refused) { today.timers.orEmpty().preventStarting(kind) }
        if (busy) return TimerBusy(kind, nameOf(person), today.timers.orEmpty()) { showTimers(close) }
        // Démarré pour une autre personne : l'afficher, sinon rien ne dirait qu'il tourne.
        val started = {
            if (person.id != data.person.id) actions.onPerson(person)
            close()
        }
        if (kind == EventKind.Breastfeeding) FeedSheet(Side.of(today.quickEntry.suggestedSide), session.entries, started)
        else TimerSheet(kind, data.hasTabs, session.entries, started)
    }

    @Composable
    private fun FreezeBag() {
        val quick = session.today.today?.quickEntry ?: return NothingYet(session.today.problem, session.onRetryToday)
        FreezeBagSheet(quick.freezerNextReference ?: 1, quick.freezerLastQuantityMl, session.bags) {
            navigator.openPanel(Panel.BagFrozen(it.reference, it.quantityMl, it.expiresOn))
        }
    }

    /** Retiré, le médicament reste celui qu'on montrait, le temps que la feuille laisse la place à la liste. */
    @Composable
    private fun medicationOf(panel: Panel.Medication): MedicationResponse? {
        val list by session.medications.list.collectAsState()
        val found = list.value?.find { it.id == panel.medicationId }
        var last by remember(panel) { mutableStateOf(found) }
        if (found != null) last = found
        return last
    }

    private fun openMedication(step: MedicationStep, medicationId: String?) = navigator.openPanel(Panel.Medication(step, person.id, medicationId))
    private fun openMedications() = navigator.openPanel(Panel.Medications(person.id))

    @Composable
    private fun Medication(panel: Panel.Medication, close: () -> Unit) {
        val list by session.medications.list.collectAsState()
        val known = list.value ?: return NothingYet(list.problem, session.medications::reload)
        val medication = medicationOf(panel)
        // Retiré par l'autre parent pendant qu'on regardait : revenir à la liste.
        val gone = panel.medicationId != null && known.none { it.id == panel.medicationId } && panel.step != MedicationStep.Remove
        LaunchedEffect(gone) { if (gone) openMedications() }
        val name = nameOf(person)
        if (panel.step == MedicationStep.Card) {
            return MedicationCardSheet(
                medication,
                known,
                name,
                session.cards,
                onOpen = { openMedication(MedicationStep.Card, it.id) },
                onRemove = { openMedication(MedicationStep.Remove, panel.medicationId) },
                onDone = ::openMedications,
            )
        }
        if (medication == null) return
        when (panel.step) {
            MedicationStep.Dose -> DoseSheet(
                medication,
                session.doses,
                onCard = if (data.hasTabs) ({ openMedication(MedicationStep.Card, medication.id) }) else null,
                onWarned = { openMedication(MedicationStep.Warning, medication.id) },
                close,
            )
            MedicationStep.Warning -> WarningSheet(medication, { openMedication(MedicationStep.LateDose, medication.id) }, close)
            MedicationStep.LateDose -> LateDoseSheet(medication, session.doses, ::openMedications, close)
            MedicationStep.Remove -> RemoveMedicationSheet(medication, name, session.cards, { openMedication(MedicationStep.Card, medication.id) }, ::openMedications)
            MedicationStep.Card -> Unit
        }
    }
}
