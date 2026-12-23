package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space

/** Une seule tuile pleine à la fois : d'un coup d'œil, dans le noir, c'est ce côté-là. */
internal enum class SideTileState {
    /** L'autre côté. */
    Other,

    /** Le côté suggéré avant la tétée, puis le côté en cours : plein, il ne change pas d'aspect sous le doigt. */
    Chosen,

    /** Le côté où on s'est arrêté : en contour, pendant qu'une pause remplit « Reprendre ». */
    Paused,
}

/**
 * Un des deux gros boutons de côté de l'écran de nuit, pour une seule main. Les deux vont dans un [EqualRow]. [detail] :
 * « 8 min · en cours ». [clickLabel] : ce que fait l'appui, pour le lecteur d'écran. [selected] : `null` avant la tétée, où la tuile la démarre ; ensuite, on y choisit le côté.
 * [busy] : comme `PrimaryButton`.
 */
@Composable
internal fun SideTile(
    text: String,
    detail: String?,
    state: SideTileState,
    onClick: () -> Unit,
    clickLabel: String? = null,
    selected: Boolean? = null,
    busy: Boolean = false,
) {
    val tap = { if (!busy) onClick() }
    PressableBox(
        Modifier.heightIn(min = TileHeight),
        tileLook(state),
        press = if (selected == null) Modifier.clickable(onClickLabel = clickLabel, role = Role.Button, onClick = tap)
        else Modifier.selectable(selected, role = Role.RadioButton, onClick = tap),
        shape = Shapes.card,
        padding = PaddingValues(Space.s),
    ) {
        Waiting(busy) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, style = Serelina.type.title)
                if (detail != null) Text(detail, Modifier.wrapsBeforeStacking(), style = Serelina.type.label, textAlign = TextAlign.Center)
            }
        }
    }
}

private val TileHeight = 92.dp

/**
 * En grande taille de texte, la précision passe à la ligne avant que les tuiles ne s'empilent ([EqualRow]). Elle change
 * quand la tétée démarre : sans ça, les tuiles bougeraient sous le doigt.
 */
private fun Modifier.wrapsBeforeStacking() = this then WrapsBeforeStacking

private object WrapsBeforeStacking : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placed = measurable.measure(constraints)
        return layout(placed.width, placed.height) { placed.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = measurable.minIntrinsicWidth(height)
}

/** Le fond passe d'un côté à l'autre en douceur : c'est lui qui dit que l'appui a compté. */
@Composable
private fun tileLook(state: SideTileState): ButtonLook {
    val colors = Serelina.colors
    val rest = Serelina.surface.secondaryFill ?: Serelina.surface.background
    val chosen = state == SideTileState.Chosen
    val fill by animatedColor(if (chosen) colors.primary else rest)
    val content by animatedColor(if (chosen) colors.onPrimary else colors.text)
    // Sans fond à lui (de jour), l'autre côté garde un contour : sinon il ne ressemble pas à un bouton.
    val bare = state == SideTileState.Other && Serelina.surface.secondaryFill != null
    val line by animatedColor(if (bare) rest else colors.primary)
    return ButtonLook(content, fill, line)
}

@Composable
private fun animatedColor(color: Color) = animateColorAsState(color, tween(APPEAR_MILLIS))
