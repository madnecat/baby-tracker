package fr.candelaresi.serelina.ui.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates

/** Les Tendances d'une personne, tenues à jour par le temps réel tant qu'un écran les montre. */
internal class TrendsModel(private val api: SerelinaApi, live: LiveUpdates, private val key: PersonKey) : ViewModel(), TrendsReader {
    // Le foyer aussi : ses fonctions décident des graphiques, et sa plage de nuit les change.
    private val answers = LiveAnswers(viewModelScope, live, LiveKind.EVENT, LiveKind.MEDICATION, LiveKind.HOUSEHOLD, personId = key.personId)

    override fun trends(period: TrendPeriod, kind: TrendKind?) =
        answers.answer(period to kind) { api.trends(key.householdId, key.personId, period.code, kind?.code) }

    override fun retry() = answers.reload()

    /** Après un changement : attend les nouveaux graphiques. Faux : ils n'ont pas pu être relus. */
    suspend fun refresh(): Boolean = answers.refresh()
}
