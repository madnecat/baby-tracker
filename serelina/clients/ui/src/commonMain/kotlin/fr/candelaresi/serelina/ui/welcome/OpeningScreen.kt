package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.flow.BrandMark
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.opening.NIGHT_SYMBOL_ALPHA
import fr.candelaresi.serelina.ui.opening.SymbolColors
import fr.candelaresi.serelina.ui.opening.Turning
import fr.candelaresi.serelina.ui.opening.TurningSymbol
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.opening_updating
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * L'ouverture de l'app, jusqu'au premier écran : la fleur tourne. La marque est à la même place que sur l'écran de
 * bienvenue. [night] : sur fond Nuit, à 3 h du matin le dégradé éblouirait. [leaving] : la fleur ralentit.
 *
 * [problem] : le serveur n'a pas répondu. On propose de réessayer, jamais de se reconnecter : la session existe
 * peut-être encore. L'app réessaie aussi d'elle-même.
 *
 * [reducedMotion] : la fleur ne tourne pas, une attente qui dure s'écrit. [markModifier] : comment la marque s'en va.
 *
 * [onLogoLongPress] : comme sur l'écran de bienvenue, qu'on ne voit jamais quand le serveur ne répond pas.
 */
@Composable
internal fun OpeningScreen(
    problem: ApiProblem?,
    onRetry: suspend () -> Unit,
    night: Boolean,
    leaving: Boolean,
    reducedMotion: Boolean,
    onLogoLongPress: (() -> Unit)?,
    markModifier: Modifier,
) = BoxWithConstraints {
    val mark = @Composable {
        BrandMark(markModifier.onLongPress(onLogoLongPress).alpha(if (night) NIGHT_SYMBOL_ALPHA else 1f)) {
            TurningSymbol(SymbolColors.OnDark, Turning.of(night, reducedMotion), turning = problem == null && !leaving)
        }
    }
    if (WindowClass.of(maxWidth) == WindowClass.Compact) {
        PhoneBrandScreen(
            night,
            mark = {
                mark()
                Box(contentAlignment = Alignment.TopCenter) {
                    // Invisible, la phrase de Bienvenue tient sa place. L'échec s'y lit : le Sable du bas est trop clair.
                    Promise(Modifier.heightIn(min = PromiseHeight).alpha(0f).clearAndSetSemantics {})
                    if (problem != null) Problem(problem) else if (reducedMotion) LateNote()
                }
            },
        ) { if (problem != null) Retry(onRetry) }
    } else {
        BrandScreen(night = night) {
            mark()
            Column(Modifier.heightIn(min = 120.dp), Arrangement.spacedBy(Space.l), Alignment.CenterHorizontally) {
                if (problem != null) {
                    Problem(problem)
                    Retry(onRetry)
                } else if (reducedMotion) {
                    LateNote()
                }
            }
        }
    }
}

/** Le logo immobile ne dit pas que l'app travaille. */
@Composable
private fun LateNote() {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1500)
        late = true
    }
    if (late) Note(stringResource(Res.string.opening_updating))
}

@Composable
private fun Problem(problem: ApiProblem) = Note(problemText(problem))

@Composable
private fun Note(text: String) = Text(
    text,
    Modifier.widthIn(max = 280.dp).semantics { liveRegion = LiveRegionMode.Polite },
    textAlign = TextAlign.Center,
    style = Serelina.type.body,
)

@Composable
private fun Retry(onRetry: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var trying by remember { mutableStateOf(false) }
    WelcomePrimaryButton(stringResource(Res.string.flow_retry), busy = trying) {
        scope.launch {
            trying = true
            onRetry()
            trying = false
        }
    }
}
