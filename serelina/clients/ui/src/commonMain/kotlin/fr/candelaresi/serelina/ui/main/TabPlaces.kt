package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.household.HouseholdView
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.trends.TrendPeriod

/** Où en est chaque onglet : le jour du Journal, la période des Tendances, la vue du Foyer. */
@Stable
internal class TabPlaces(journal: MutableState<JournalPlace>, period: MutableState<TrendPeriod>, household: MutableState<HouseholdView>) {
    var journal by journal

    /** Gardée d'un graphique à l'autre, et d'une personne à l'autre. */
    var period by period
    var household by household
}

/** [personId] : pour une autre personne, le Journal repart d'aujourd'hui. */
@Composable
internal fun rememberTabPlaces(personId: String): TabPlaces {
    val journal = rememberSerializable(personId, stateSerializer = JournalPlace.serializer()) { mutableStateOf(JournalPlace()) }
    val period = rememberSaveable { mutableStateOf(TrendPeriod.Week) }
    val household = rememberSaveable { mutableStateOf(HouseholdView.People) }
    return remember(journal) { TabPlaces(journal, period, household) }
}
