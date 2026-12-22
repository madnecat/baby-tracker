package fr.candelaresi.serelina.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** L'opacité d'un élément tant que le doigt est dessus. */
internal const val PRESSED_ALPHA = 0.5f

/** Le retour à la normale, une fois le doigt levé. */
internal const val RELEASE_MILLIS = 250

/**
 * L'effet d'appui d'iOS, que Compose ne fournit pas : l'élément s'atténue dès l'appui, puis revient en douceur.
 * Dans une liste qui défile, Compose attend un instant avant l'appui, comme iOS : le doigt va peut-être défiler.
 *
 * `SerelinaTheme` le pose une fois pour toutes : `Modifier.clickable` et ses variantes le prennent tout seuls.
 * L'effet ne touche que ce qui est dessiné **après** `clickable` : écrire `clickable` avant `background`.
 */
internal object FadeIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FadeNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = -1
}

private class FadeNode(private val interactions: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val alpha = Animatable(1f)
    private val paint = Paint()

    // Le nœud s'attache à l'écran, puis s'en détache : `coroutineScope` s'arrête avec lui.
    override fun onAttach() {
        coroutineScope.launch {
            val presses = mutableSetOf<PressInteraction.Press>()
            var release: Job? = null
            interactions.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses += interaction
                    is PressInteraction.Release -> presses -= interaction.press
                    is PressInteraction.Cancel -> presses -= interaction.press
                    else -> return@collect
                }
                release?.cancel()
                // Atténué d'un coup : même un appui très bref se voit, puisque seul le retour est animé.
                release = if (presses.isNotEmpty()) {
                    alpha.snapTo(PRESSED_ALPHA)
                    null
                } else {
                    launch { alpha.animateTo(1f, tween(RELEASE_MILLIS)) }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val current = alpha.value
        if (current == 1f) {
            drawContent()
            return
        }
        // Tout l'élément sur un calque, puis le calque atténué : le texte et le fond pâlissent ensemble.
        paint.alpha = current
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            canvas.restore()
        }
    }
}
