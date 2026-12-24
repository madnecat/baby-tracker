package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** D'où viennent les réponses du Journal : le serveur ([JournalModel]), ou la page de démonstration. */
internal interface JournalReader {
    fun <T> answer(query: JournalQuery<T>): StateFlow<Resource<T>>

    /** Le nom de chaque membre, par compte : qui a noté. Vide tant qu'on ne sait pas. */
    val authors: StateFlow<Map<String, String>>

    /** Une correction ou un effacement refusé après avoir quitté son écran. */
    val missed: ApiProblem?

    fun retry()
}

/** La réponse à [query], tenue à jour tant que l'écran la montre. */
@Composable
internal fun <T> JournalReader.read(query: JournalQuery<T>): Resource<T> = key(this, query) {
    // Sous `key` : changer de jour ne montre jamais, même une image, la réponse d'un autre.
    val answer by remember { answer(query) }.collectAsStateWithLifecycle()
    answer
}
