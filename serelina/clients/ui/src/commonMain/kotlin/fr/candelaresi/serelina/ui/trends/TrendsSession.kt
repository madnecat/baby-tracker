package fr.candelaresi.serelina.ui.trends

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.TrendsResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.NightRange
import kotlinx.coroutines.flow.StateFlow

/** Les Tendances d'une personne : ce qu'elles lisent, et ce qu'elles changent. Vient du serveur, ou de la page de démonstration. */
internal class TrendsSession(
    val person: MePerson,
    val reader: TrendsReader,
    val choice: ChartChoice,
    val suggestion: SuggestionAnswer,
    val growth: GrowthSession,
    /** La plage de nuit du foyer, si elle est connue. */
    val night: NightRange? = null,
    /** Le côté par lequel commencer la prochaine tétée. */
    val nextSide: Side? = null,
    /** Le choix des graphiques vaut pour tous : à dire quand il y en a plusieurs. */
    val severalChildren: Boolean = false,
)

internal interface TrendsReader {
    /** [kind] : ce graphique seul ; `null`, ceux que ce compte a choisis. */
    fun trends(period: TrendPeriod, kind: TrendKind? = null): StateFlow<Resource<TrendsResponse>>

    /** Par « Réessayer ». */
    fun retry()
}

/** Les graphiques affichés, choisis dans « Personnaliser ». */
internal interface ChartChoice {
    /** Un choix pas encore visible dans les Tendances ; `null` : elles sont à jour. */
    val pending: List<TrendKind>?
    val problem: ApiProblem?

    fun show(kinds: List<TrendKind>)
    fun retry()
}

/** La réponse à la suggestion « Nuit et siestes » (planche H4.3). */
internal interface SuggestionAnswer {
    /** Le bouton touché, jusqu'à ce que les graphiques soient à jour : vrai pour « Activer ». */
    val answering: Boolean?
    val problem: ApiProblem?

    fun answer(accept: Boolean)
}
