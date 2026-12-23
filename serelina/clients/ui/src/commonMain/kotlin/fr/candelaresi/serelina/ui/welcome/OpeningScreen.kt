package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Spinner
import fr.candelaresi.serelina.ui.flow.BrandMark
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.server_retry
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.client.call.body
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Une réponse plus rapide n'affiche rien de plus que la marque. */
private const val WAIT_VISIBLE_MILLIS = 1_500L

/**
 * L'ouverture de l'app, avant de savoir qui est connecté. La marque est à la même place que sur l'écran de bienvenue.
 *
 * [problem] : le serveur n'a pas répondu. On propose de réessayer, jamais de se reconnecter : la session existe
 * peut-être encore. L'app réessaie aussi d'elle-même.
 */
@Composable
internal fun OpeningScreen(problem: ApiProblem?, onRetry: suspend () -> Unit) = BrandScreen {
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WAIT_VISIBLE_MILLIS)
        waiting = true
    }
    BrandMark()
    Column(Modifier.heightIn(min = 120.dp), Arrangement.spacedBy(Space.l), Alignment.CenterHorizontally) {
        if (problem != null) {
            Text(
                problemText(problem),
                Modifier.widthIn(max = 280.dp).semantics { liveRegion = LiveRegionMode.Polite },
                textAlign = TextAlign.Center,
                style = Serelina.type.body,
            )
            Retry(onRetry)
        } else if (waiting) {
            Spinner()
        }
    }
}

@Composable
private fun Retry(onRetry: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var trying by remember { mutableStateOf(false) }
    WelcomePrimaryButton(stringResource(Res.string.server_retry), busy = trying) {
        scope.launch {
            trying = true
            onRetry()
            trying = false
        }
    }
}
