package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.growth.GrowthModel
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.growth.MeasureFormModel
import fr.candelaresi.serelina.ui.growth.MeasureRemovalModel
import fr.candelaresi.serelina.ui.growth.ReferenceModel
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.today.TodayModel
import fr.candelaresi.serelina.ui.trends.ChartChoiceModel
import fr.candelaresi.serelina.ui.trends.SuggestionModel
import fr.candelaresi.serelina.ui.trends.TrendsModel
import fr.candelaresi.serelina.ui.trends.TrendsSession

/** Les modèles des Tendances et de la croissance, pour [person] : la personne affichée. [onUnseen] : un envoi perdu, feuille déjà fermée. */
@Composable
internal fun connectedTrends(
    app: AppModel,
    account: String,
    household: MeHousehold,
    person: MePerson,
    today: TodayModel,
    nextSide: Side?,
    onUnseen: (Panel) -> Unit,
): TrendsSession {
    val key = PersonKey(household.id, person.id)
    val name = "$account/${person.id}/${household.timezone}"
    val trends = viewModel(key = "trends/$name") { TrendsModel(app.api, app.live, key) }
    return TrendsSession(
        person,
        trends,
        // Ses fonctions disent quels graphiques elle a : les autres restent pour les autres personnes.
        choice = viewModel(key = "trends-choice/$name/${person.features.sorted()}") { ChartChoiceModel(app.api, household.id, person, trends::refresh) },
        suggestion = viewModel(key = "trends-suggestion/$name") {
            SuggestionModel(app.api, key) {
                today.retry()
                trends.refresh()
            }
        },
        growth = connectedGrowth(app, account, household, person, onUnseen),
        night = app.night.range,
        nextSide = nextSide,
        severalChildren = household.persons.count { it.isChild } > 1,
    )
}

/** La croissance de [person] : la personne affichée, ou celle pour qui une feuille est ouverte. */
@Composable
internal fun connectedGrowth(app: AppModel, account: String, household: MeHousehold, person: MePerson, onUnseen: (Panel) -> Unit): GrowthSession {
    val key = PersonKey(household.id, person.id)
    val name = "$account/${person.id}/${household.timezone}"
    val growth = viewModel(key = "growth/$name") { GrowthModel(app.api, app.live, key) }
    return GrowthSession(
        person,
        growth,
        changes = viewModel(key = "growth-changes/$name") { MeasureFormModel(app.api, key, growth::refresh, onUnseen) },
        removal = viewModel(key = "growth-removal/$name") { MeasureRemovalModel(app.api, key, growth::refresh, onUnseen) },
        reference = viewModel(key = "growth-reference/$name") { ReferenceModel(app.api, key, growth::refresh, onUnseen) },
    )
}
