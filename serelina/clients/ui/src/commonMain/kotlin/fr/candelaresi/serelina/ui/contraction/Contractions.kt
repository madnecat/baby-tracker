package fr.candelaresi.serelina.ui.contraction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** L'intensité choisie pour une contraction, tant que l'écran n'a pas relu la réponse du serveur. */
@Immutable
internal data class ChosenIntensity(val contractionId: String, val intensity: Intensity?)

/** Les contractions d'une personne : ses séries, et l'intensité dite après coup. Vient du serveur, ou de la page de démonstration. */
internal interface Contractions {
    /** Toutes les séries, avec celle de [seriesId] en détail. `null` : la plus récente. */
    fun answer(seriesId: String?): StateFlow<Resource<ContractionsResponse>>

    val chosen: ChosenIntensity?

    /** L'intensité n'a pas pu être enregistrée. */
    val refused: ApiProblem?

    fun choose(contractionId: String, intensity: Intensity?)
    fun retry()
}

/** La réponse, tenue à jour tant que l'écran la montre. */
@Composable
internal fun Contractions.read(seriesId: String? = null): Resource<ContractionsResponse> = key(this, seriesId) {
    val answer by remember { answer(seriesId) }.collectAsStateWithLifecycle()
    answer
}

/** Celle qu'on vient de toucher, sinon celle du serveur. */
internal fun Contractions.intensityOf(contraction: ContractionResponse): Intensity? =
    chosen?.takeIf { it.contractionId == contraction.id }.let { if (it != null) it.intensity else Intensity.of(contraction.intensity) }
