package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.medication.DoseSheet
import fr.candelaresi.serelina.ui.medication.LateDoseSheet
import fr.candelaresi.serelina.ui.medication.MedicationCardSheet
import fr.candelaresi.serelina.ui.medication.MedicationListSheet
import fr.candelaresi.serelina.ui.medication.RemoveMedicationSheet
import fr.candelaresi.serelina.ui.medication.WarningSheet
import fr.candelaresi.serelina.ui.medication.shownName
import fr.candelaresi.serelina.ui.navigation.MedicationStep
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.card_add
import fr.candelaresi.serelina.ui.resources.card_title
import fr.candelaresi.serelina.ui.resources.late_dose
import fr.candelaresi.serelina.ui.resources.medications
import fr.candelaresi.serelina.ui.resources.remove_title
import fr.candelaresi.serelina.ui.units.Dose
import org.jetbrains.compose.resources.stringResource

/** Les feuilles autour d'un médicament : la liste, une dose, l'avertissement, la fiche. */
internal class MedicationPanels(private val navigator: Navigator, private val data: MainData) {
    private val session get() = data.log
    private val person get() = session.person

    @Composable
    fun title(panel: Panel.Medication): String {
        val medication = medicationOf(panel)
        val name = medication?.shownName.orEmpty()
        return when (panel.step) {
            MedicationStep.Dose, MedicationStep.Warning -> name
            MedicationStep.LateDose -> stringResource(Res.string.late_dose)
            MedicationStep.Card -> if (panel.medicationId == null) stringResource(Res.string.card_add) else stringResource(Res.string.card_title, name)
            MedicationStep.Remove -> stringResource(Res.string.remove_title, name)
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

    private fun open(step: MedicationStep, medicationId: String?, dose: Dose? = null) = navigator.openPanel(Panel.Medication(step, person.id, medicationId, dose))
    private fun openList() = navigator.openPanel(Panel.Medications(person.id))

    @Composable
    fun Listing() = MedicationListSheet(session.medications, session.doses, data.hasTabs, onOpen = { step, id -> open(step, id) })

    @Composable
    fun Content(panel: Panel.Medication, close: () -> Unit) {
        val list by session.medications.list.collectAsState()
        val known = list.value ?: return NothingYet(list.problem, session.medications::reload)
        val medication = medicationOf(panel)
        // Retiré par l'autre parent pendant qu'on regardait : revenir à la liste.
        val gone = panel.medicationId != null && known.none { it.id == panel.medicationId } && panel.step != MedicationStep.Remove
        LaunchedEffect(gone) { if (gone) openList() }
        val name = nameOf(person)
        if (panel.step == MedicationStep.Card) {
            return MedicationCardSheet(
                medication,
                known,
                name,
                session.cards,
                onOpen = { open(MedicationStep.Card, it.id) },
                onRemove = { open(MedicationStep.Remove, panel.medicationId) },
                onDone = ::openList,
            )
        }
        if (medication == null) return
        when (panel.step) {
            MedicationStep.Dose -> DoseSheet(
                medication,
                session.doses,
                onCard = if (data.hasTabs) ({ open(MedicationStep.Card, medication.id) }) else null,
                onWarned = { open(MedicationStep.Warning, medication.id, it) },
                close,
            )
            MedicationStep.Warning -> WarningSheet(medication, { open(MedicationStep.LateDose, medication.id, panel.dose) }, close)
            MedicationStep.LateDose -> LateDoseSheet(medication, panel.dose, session.doses, ::openList, close)
            MedicationStep.Remove -> RemoveMedicationSheet(medication, name, session.cards, { open(MedicationStep.Card, medication.id) }, ::openList)
            MedicationStep.Card -> Unit
        }
    }
}
