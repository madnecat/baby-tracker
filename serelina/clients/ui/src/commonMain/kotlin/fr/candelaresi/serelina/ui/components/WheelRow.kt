package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.tabular
import kotlinx.coroutines.launch

/**
 * Une valeur de la roue : grande et en gras au milieu, avec [unit] ; plus petite et plus pâle en s'éloignant.
 *
 * [distance] : son écart au milieu, en lignes. Il est lu au dessin, à chaque image : la valeur grandit avec le doigt au
 * lieu de sauter d'une taille à l'autre, et rien n'est recomposé pendant le défilement.
 */
@Composable
internal fun WheelRow(
    value: String,
    unit: String?,
    large: Boolean,
    height: Dp,
    distance: () -> Float,
    onTap: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    val drawing = rememberWheelText(value, unit, large)
    Spacer(
        Modifier.fillMaxWidth().height(height)
            .pointerInput(Unit) { detectTapGestures { scope.launch { currentOnTap() } } }
            .drawBehind { drawing.draw(this, distance()) },
    )
}

@Composable
private fun rememberWheelText(value: String, unit: String?, large: Boolean): WheelText {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val type = Serelina.type
    val colors = Serelina.colors
    val chosen = if (large) type.wheelValue else type.figure
    val near = if (large) 20.sp else 17.sp
    val far = if (large) 17.sp else 15.sp
    // En pixels : Android agrandit moins les grands textes que les petits.
    val sizes = with(LocalDensity.current) { WheelSizes(chosen.fontSize.toPx(), near.toPx(), far.toPx()) }
    val neighbour = type.body.copy(fontSize = near).tabular()
    val unitStyle = (if (large) type.title else type.body).copy(fontWeight = type.body.fontWeight)
    return remember(measurer, value, unit, chosen, neighbour, unitStyle, sizes, colors) {
        WheelText(
            sizes,
            chosen = measurer.measure(value, chosen, softWrap = false, maxLines = 1),
            neighbour = measurer.measure(value, neighbour, softWrap = false, maxLines = 1),
            unit = unit?.let { measurer.measure(it, unitStyle, softWrap = false, maxLines = 1) },
            WheelColors(colors.text, colors.text2, colors.text3),
        )
    }
}

/** Les tailles d'écriture, en pixels, d'une valeur choisie, d'une voisine, et des suivantes. */
private data class WheelSizes(val chosen: Float, val near: Float, val far: Float) {
    fun at(distance: Float) = if (distance < 1) lerp(chosen, near, distance) else lerp(near, far, (distance - 1).coerceAtMost(1f))
}

private class WheelColors(val chosen: Color, val near: Color, val far: Color)

/** Une valeur mesurée dans ses deux graisses, prête à être dessinée à n'importe quel endroit de la roue. */
private class WheelText(
    private val sizes: WheelSizes,
    private val chosen: TextLayoutResult,
    private val neighbour: TextLayoutResult,
    private val unit: TextLayoutResult?,
    private val colors: WheelColors,
) {
    fun draw(scope: DrawScope, distance: Float) = with(scope) {
        val size = sizes.at(distance)
        // 1 au milieu, 0 dès la ligne d'à côté.
        val choice = (1 - distance).coerceAtLeast(0f)
        val gap = UnitGap.toPx()
        // Au milieu, la valeur et son unité sont centrées ensemble ; une voisine l'est seule.
        val middle = Offset(center.x - (unit?.let { (gap + it.size.width) / 2 } ?: 0f) * choice, center.y)

        if (choice < 1) scale(size / sizes.near, middle) {
            val color = lerp(colors.near, colors.far, (distance - 1).coerceIn(0f, 1f))
            drawText(neighbour, color, middle - neighbour.middle, alpha = 1 - choice)
        }
        if (choice > 0) scale(size / sizes.chosen, middle) {
            val corner = middle - chosen.middle
            drawText(chosen, colors.chosen, corner, alpha = choice)
            if (unit != null) {
                val sameLine = corner.y + chosen.firstBaseline - unit.firstBaseline
                drawText(unit, colors.near, Offset(corner.x + chosen.size.width + gap, sameLine), alpha = choice)
            }
        }
    }
}

private val TextLayoutResult.middle get() = Offset(size.width / 2f, size.height / 2f)
