package fr.candelaresi.serelina.ui.main

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.freezer.BagForm
import fr.candelaresi.serelina.ui.log.EntryForm
import fr.candelaresi.serelina.ui.medication.DoseForm
import fr.candelaresi.serelina.ui.medication.MedicationCardForm
import fr.candelaresi.serelina.ui.medication.MedicationList
import fr.candelaresi.serelina.ui.today.TodayState

/**
 * Tout ce dont les feuilles de saisie ont besoin, pour la personne choisie dans « Noter », qui n'est pas toujours celle
 * affichée. [today] : son Aujourd'hui, pour les valeurs probables et les minuteurs en cours.
 */
internal class LogSession(
    val person: MePerson,
    val today: TodayState,
    val onRetryToday: () -> Unit,
    val entries: EntryForm,
    val medications: MedicationList,
    val doses: DoseForm,
    val cards: MedicationCardForm,
    val bags: BagForm,
    /** Sans feuille : la contraction commence à l'appui. */
    val onStartContraction: () -> Unit,
)
