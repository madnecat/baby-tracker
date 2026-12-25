package fr.candelaresi.serelina.ui.trends.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.DragHandle
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.MoveHandle
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_grip_vertical
import fr.candelaresi.serelina.ui.resources.trends_available
import fr.candelaresi.serelina.ui.resources.trends_drop
import fr.candelaresi.serelina.ui.resources.trends_shown
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.trends.TrendKind
import io.ktor.client.call.body
import org.jetbrains.compose.resources.stringResource

/**
 * Les deux colonnes de « Personnaliser » (planche H10.3) : on range et on ajoute en tirant une poignée d'un côté à
 * l'autre. Pendant le geste, les lignes montrent déjà le résultat ; il ne s'enregistre qu'au lâcher.
 */
@Composable
internal fun ChartBoard(charts: ShownCharts, onChange: (ShownCharts) -> Unit) {
    val drag = remember { BoardDrag() }
    drag.charts = charts
    drag.onChange = onChange
    val preview = drag.preview ?: charts
    Box(Modifier.onGloballyPositioned { drag.board = it }.boardDrags(drag)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(Space.m)) {
                GroupName(stringResource(Res.string.trends_shown))
                ListCard {
                    preview.shown.forEach { kind ->
                        key(kind) {
                            BoardRow(kind, drag, last = kind == preview.shown.last(), charts) { HideAction(it, charts.canHide) { onChange(charts.hide(kind)) } }
                        }
                    }
                }
                if (preview.rest.isNotEmpty()) DropPlace()
            }
            Column(Modifier.weight(1f).onGloballyPositioned { drag.rest = it }, Arrangement.spacedBy(Space.m)) {
                GroupName(stringResource(Res.string.trends_available))
                if (preview.rest.isNotEmpty()) ListCard {
                    preview.rest.forEach { kind ->
                        key(kind) { BoardRow(kind, drag, last = kind == preview.rest.last(), charts) { ShowAction(it) { onChange(charts.show(kind)) } } }
                    }
                }
            }
        }
        drag.kind?.let { DraggedChart(it, drag) }
    }
}

@Composable
private fun BoardRow(kind: TrendKind, drag: BoardDrag, last: Boolean, charts: ShownCharts, action: @Composable (String) -> Unit) {
    DisposableEffect(kind) { onDispose { drag.handles -= kind } }
    // La ligne tirée est sous le doigt : ici, sa place en pâle.
    Box(Modifier.onGloballyPositioned { drag.rows[kind] = it }.alpha(if (drag.kind == kind) HELD_ALPHA else 1f)) {
        ChartRow(kind, last, handle = { name ->
            val index = charts.shown.indexOf(kind)
            fun moveTo(target: Int) = { drag.onChange(charts.show(kind, target)) }
            val up = if (index > 0) moveTo(index - 1) else null
            val down = if (index in 0 until charts.shown.lastIndex) moveTo(index + 1) else null
            DragHandle(name, MoveHandle(Modifier.onGloballyPositioned { drag.handles[kind] = it }, up, down))
        }, action)
    }
}

private const val HELD_ALPHA = 0.35f

/** « Déposer ici pour afficher » : dit que les deux colonnes communiquent. */
@Composable
private fun DropPlace() {
    val line = Serelina.colors.text3
    Box(
        Modifier.fillMaxWidth().heightIn(min = 66.dp).drawBehind {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            drawRoundRect(line, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(Sizes.hairline.toPx(), pathEffect = dashes))
        },
        Alignment.Center,
    ) { CardLabel(stringResource(Res.string.trends_drop)) }
}

/** Le graphique qui suit le doigt ou la souris. */
@Composable
private fun DraggedChart(kind: TrendKind, drag: BoardDrag) = OnCard {
    val width = with(LocalDensity.current) { drag.heldWidth.toDp() }
    Row(
        Modifier.offset { drag.heldAt }.width(width).background(Serelina.surface.background, Shapes.field).border(Sizes.buttonLine, Serelina.colors.text, Shapes.field)
            .heightIn(min = 60.dp).padding(horizontal = Space.m),
        Arrangement.spacedBy(Space.m),
        Alignment.CenterVertically,
    ) {
        Icon(Res.drawable.ic_grip_vertical, label = null, size = 18.dp, color = Serelina.colors.text2)
        Text(stringResource(kind.label), style = Serelina.type.body)
    }
}
