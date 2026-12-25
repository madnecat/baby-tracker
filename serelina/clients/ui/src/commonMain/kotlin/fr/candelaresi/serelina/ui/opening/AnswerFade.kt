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

    /** [screen] contient l'écran d'aujourd'hui, et pas celui d'un retour précédent. */
    private var recorded = false

    /** La prochaine réponse arrivera en fondu. */
    fun expect() {
        expected = true
        recorded = false
    }

    /** Prend l'image de l'écran, avant d'y mettre la réponse. Vrai : il y a une image à fondre. */
    suspend fun captureBefore(covered: Boolean): Boolean {
        if (!expected) return false
        before = if (!covered && recorded) screen.toImageBitmap() else null
        opacity.snapTo(1f)
        expected = false
        return before != null
    }

    suspend fun fadeOut() {
        try {
            opacity.animateTo(0f, tween(FADE_MILLIS))
        } finally {
            // Aussi quand l'app repart au milieu du fondu : l'ancienne image resterait posée sur l'écran.
            before = null
        }
    }

    val modifier = Modifier.drawWithContent {
        if (expected) {
            screen.record { this@drawWithContent.drawContent() }
            recorded = true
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

/**
 * La valeur de [answers] à afficher, tant que l'app est visible. Pas `collectAsStateWithLifecycle` : il faut prendre
 * l'image de l'ancien écran avant d'afficher la réponse. [covered] : la fleur cache l'écran, pas besoin de fondu.
 */
@Composable
internal fun <T> AnswerFade.collectWithFade(answers: StateFlow<T>, covered: () -> Boolean): T {
    var shown by remember(answers) { mutableStateOf(answers.value) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(this, answers, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            coroutineScope {
                answers.collect { answer ->
                    // La valeur déjà affichée, relue au retour : le fondu attend la suivante.
                    if (answer === shown) return@collect
                    val fading = captureBefore(covered())
                    shown = answer
                    if (fading) launch { fadeOut() }
                }
            }
        }
    }
    return shown
}
