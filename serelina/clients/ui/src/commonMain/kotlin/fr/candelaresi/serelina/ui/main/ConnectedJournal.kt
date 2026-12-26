package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.contraction.Contractions
import fr.candelaresi.serelina.ui.contraction.ContractionsModel
import fr.candelaresi.serelina.ui.journal.JournalFormModel
import fr.candelaresi.serelina.ui.journal.JournalModel
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.today.TodayModel

/** Les contractions de [person] : la personne affichée. */
@Composable
internal fun connectedContractions(app: AppModel, account: String, household: MeHousehold, person: MePerson, today: TodayModel): Contractions =
    viewModel(key = "contractions/$account/${person.id}/${household.timezone}") {
        ContractionsModel(app.api, app.live, PersonKey(household.id, person.id), today::refresh) { today.today.value.value?.serverNow }
    }

/** Les modèles du Journal, pour [person] : la personne affichée. */
@Composable
internal fun connectedJournal(app: AppModel, account: String, household: MeHousehold, person: MePerson, contractions: Contractions): JournalSession {
    val key = PersonKey(household.id, person.id)
    val name = "$account/${person.id}/${household.timezone}"
    val today = todayModel(app, account, key, household.timezone)
    val journal = viewModel(key = "journal/$name") { JournalModel(app.api, app.live, key) }
    val onChanged = suspend {
        // Aujourd'hui et les séries aussi : ils comptent cette saisie.
        today.retry()
        contractions.reload()
        journal.refresh()
    }
    return JournalSession(
        person,
        journal,
        changes = viewModel(key = "journal-changes/$name") { JournalFormModel(app.api, key, onChanged, journal::missed) },
        removal = viewModel(key = "journal-removal/$name") { JournalFormModel(app.api, key, onChanged, journal::missed) },
    )
}
