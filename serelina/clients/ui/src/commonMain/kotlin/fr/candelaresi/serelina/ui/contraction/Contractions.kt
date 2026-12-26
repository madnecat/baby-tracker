package fr.candelaresi.serelina.ui.contraction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.live.Resource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

internal val ContractionResponse.start: Instant get() = Instant.parse(startedAt)
internal val ContractionResponse.end: Instant? get() = endedAt?.let(Instant::parse)
internal val ContractionSeriesResponse.start: Instant get() = Instant.parse(startedAt)
internal val ContractionSeriesResponse.end: Instant? get() = endedAt?.let(Instant::parse)

/** Les contractions d'une personne : ses séries, et l'intensité dite après coup. Vient du serveur, ou de la page de démonstration. */
internal interface Contractions {
    /** Toutes les séries, avec celle de [seriesId] en détail. `null` : la plus récente. */
    fun answer(seriesId: String?): StateFlow<Resource<ContractionsResponse>>

    /** L'intensité choisie, par contraction, tant que l'écran n'a pas relu la réponse du serveur. */
    val chosen: Map<String, Intensity?>

    /** L'intensité n'a pas pu être enregistrée. */
    val refused: ApiProblem?

    fun choose(contractionId: String, intensity: Intensity?)
    fun reload()
}

/** La réponse, tenue à jour tant que l'écran la montre. */
@Composable
internal fun Contractions.read(seriesId: String? = null): Resource<ContractionsResponse> = key(this, seriesId) {
    val answer by remember { answer(seriesId) }.collectAsStateWithLifecycle()
    answer
}

/** Celle qu'on vient de toucher, sinon celle du serveur. */
internal fun Contractions.intensityOf(contraction: ContractionResponse): Intensity? =
    if (contraction.id in chosen) chosen[contraction.id] else Intensity.of(contraction.intensity)

/** Une heure de calme finit une série, et « 1 h » se compte jusqu'à maintenant : le temps qui passe change l'écran sans aucun avis. */
@Composable
internal fun ReloadEveryMinute(contractions: Contractions) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, contractions) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(1.minutes)
                contractions.reload()
            }
        }
    }
}
