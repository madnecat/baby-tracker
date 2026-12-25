package fr.candelaresi.serelina.ui.opening

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val FADE_MILLIS = 400

/**
 * Au retour dans l'app, la première réponse peut tout changer d'un coup. Une image de l'ancien écran s'efface alors
 * par-dessus le nouveau, qui répond déjà aux appuis.
 */
@Stable
internal class AnswerFade(private val screen: GraphicsLayer) {
    private var expected by mutableStateOf(false)
    private var before by mutableStateOf<ImageBitmap?>(null)
    private val opacity = Animatable(0f)

    /** La prochaine réponse arrivera en fondu. */
    fun expect() {
        expected = true
    }

    /** L'image de l'écran avant la réponse, à prendre avant de l'afficher. Faux : rien à fondre. */
    suspend fun keep(covered: Boolean): Boolean {
        if (!expected) return false
        if (!covered && screen.size.width > 0) before = screen.toImageBitmap()
        opacity.snapTo(1f)
        expected = false
        return before != null
    }

    suspend fun fadeOut() {
        opacity.animateTo(0f, tween(FADE_MILLIS))
        before = null
    }

    val modifier = Modifier.drawWithContent {
        if (expected) {
            screen.record { this@drawWithContent.drawContent() }
            drawLayer(screen)
        } else {
            drawContent()
        }
        before?.let { drawImage(it, alpha = opacity.value) }
    }
}

@Composable
internal fun rememberAnswerFade(): AnswerFade {
    val layer = rememberGraphicsLayer()
    return remember(layer) { AnswerFade(layer) }
}

/** La valeur de [answers] à afficher, tant que l'app est visible. [covered] : la fleur cache l'écran, pas besoin de fondu. */
@Composable
internal fun <T> AnswerFade.shown(answers: StateFlow<T>, covered: () -> Boolean): T {
    var shown by remember(answers) { mutableStateOf(answers.value) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(this, answers, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            coroutineScope {
                answers.collect { answer ->
                    // La valeur déjà affichée, relue au retour : le fondu attend la suivante.
                    if (answer === shown) return@collect
                    val fading = keep(covered())
                    shown = answer
                    if (fading) launch { fadeOut() }
                }
            }
        }
    }
    return shown
}
