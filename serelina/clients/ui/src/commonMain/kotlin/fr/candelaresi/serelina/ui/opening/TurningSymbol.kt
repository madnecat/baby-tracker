package fr.candelaresi.serelina.ui.opening

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.BrandColors

/** Les couleurs du symbole, celles des fichiers `serelina-symbole-sur-fond-*.svg` (design/assets/svg). */
internal enum class SymbolColors(val dots: Color, val petals: Color) {
    OnLight(BrandColors.Slate, BrandColors.Sand.copy(alpha = 0.6f)),
    OnDark(BrandColors.LightSand, BrandColors.Cream.copy(alpha = 0.75f)),
}

/** En degrés par seconde. Les points vont du plus petit au plus gros, comme une traîne ; la fleur, dans l'autre sens. */
internal enum class Turning(val dots: Float, val petals: Float) {
    Day(dots = 150f, petals = -60f),
    Night(dots = 90f, petals = -36f),

    /** « Réduire les animations » : le logo immobile. */
    Still(dots = 0f, petals = 0f),
    ;

    companion object {
        fun of(night: Boolean, reducedMotion: Boolean) = when {
            reducedMotion -> Still
            night -> Night
            else -> Day
        }
    }
}

/** La nuit, le logo éclaire moins. */
internal const val NIGHT_SYMBOL_ALPHA = 0.7f

/** Le temps de prendre sa vitesse, et de la perdre. */
private const val EASING_SECONDS = 0.35f

/** Le symbole de la marque, dont la fleur et les points tournent en sens inverse tant que [turning]. */
@Composable
internal fun TurningSymbol(colors: SymbolColors, speed: Turning, turning: Boolean, modifier: Modifier = Modifier) {
    // Du temps passé à tourner, en secondes : lu seulement au moment de dessiner.
    var turned by remember { mutableFloatStateOf(0f) }
    var pace by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(turning, speed) {
        if (speed == Turning.Still) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (turning || pace > 0f) {
            withFrameNanos { now ->
                // Une image en retard ne fait pas sauter la fleur.
                val elapsed = ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                pace = (pace + (if (turning) elapsed else -elapsed) / EASING_SECONDS).coerceIn(0f, 1f)
                turned += elapsed * pace
            }
        }
    }
    Canvas(modifier.size(132.dp)) {
        scale(size.minDimension / SIDE, pivot = Offset.Zero) {
            rotate(turned * speed.dots, Center) { dots(colors.dots) }
            rotate(turned * speed.petals, Center) { petals(colors.petals) }
        }
    }
}

// Le dessin des fichiers SVG, dans leur carré de 100.
private const val SIDE = 100f
private val Center = Offset(50f, 50f)
private const val DOTS = 12
private const val PETALS = 5
private val Petal = Size(14.8f, 19f)

private fun DrawScope.dots(color: Color) = repeat(DOTS) {
    val growth = it / (DOTS - 1f)
    rotate(it * 360f / DOTS, Center) {
        drawCircle(color.copy(alpha = 0.3f + 0.7f * growth), radius = 2.2f + 5f * growth, center = Center - Offset(0f, 35f))
    }
}

private fun DrawScope.petals(color: Color) = repeat(PETALS) {
    rotate(it * 360f / PETALS, Center) {
        drawOval(color, topLeft = Center - Offset(Petal.width / 2, 10f + Petal.height / 2), size = Petal)
    }
}
