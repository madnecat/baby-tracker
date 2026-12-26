package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.freezer.FreezeBagModel
import fr.candelaresi.serelina.ui.log.EntryModel
import fr.candelaresi.serelina.ui.medication.DoseModel
import fr.candelaresi.serelina.ui.medication.MedicationCardModel
import fr.candelaresi.serelina.ui.medication.MedicationsModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.today.TodayState

/** Les modèles des feuilles de saisie, pour [person] : la personne choisie dans « Noter ». [onUnseen] : voir [UnseenModel]. */
@Composable
internal fun connectedLog(app: AppModel, account: String, household: MeHousehold, person: MePerson, onUnseen: (Panel) -> Unit): LogSession {
    val key = PersonKey(household.id, person.id)
    val name = "$account/${person.id}/${household.timezone}"
    val today = todayModel(app, account, key, household.timezone)
    val answer by today.today.collectAsStateWithLifecycle()
    val medications = viewModel(key = "medications/$name") { MedicationsModel(app.api, app.live, key) }
    return LogSession(
        person,
        TodayState(answer.value, answer.problem),
        today::retry,
        entries = viewModel(key = "entries/$name") { EntryModel(app.api, key, today::exactNow, today::retry, onUnseen) },
        medications = medications,
        doses = viewModel(key = "doses/$name") { DoseModel(app.api, key, medications, { today.clock }, today::exactNow, onSaved = today::retry, onUnseen = onUnseen) },
        cards = viewModel(key = "cards/$name") { MedicationCardModel(app.api, key, medications, today::retry, onUnseen) },
        bags = viewModel(key = "bags/$name") { FreezeBagModel(app.api, household.id, today::retry, onUnseen) },
        onStartContraction = today::startContraction,
    )
}

/** L'envoi raté dont la feuille est déjà fermée. À part des autres modèles : il concerne parfois une autre personne que celle affichée. */
internal class UnseenModel : ViewModel() {
    var panel by mutableStateOf<Panel?>(null)
}
