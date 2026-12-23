package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import fr.candelaresi.serelina.ui.event.start
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Le temps que met une ligne à prendre sa nouvelle place. */
private const val MOVE_MILLIS = 180

/** Ce qui déplace une ligne. [drag] : à poser sur la poignée. [onUp], [onDown] : `null` au bout de la liste. */
internal class MoveHandle(val drag: Modifier, val onUp: (() -> Unit)?, val onDown: (() -> Unit)?)

/**
 * Une colonne qu'on range en tirant une poignée. Les autres lignes s'écartent pendant le geste ; [onReorder] n'est appelé
 * qu'au lâcher, et seulement si l'ordre a changé.
 */
@Composable
internal fun <T : Any> ReorderableColumn(items: List<T>, onReorder: (List<T>) -> Unit, row: @Composable (T, MoveHandle, last: Boolean) -> Unit) {
    val coroutines = rememberCoroutineScope()
    val state = remember { ReorderState<T>(coroutines) }
    state.sync(items)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val order = state.order
    val tops = order.associateWith { item ->
        val target = state.topOf(item)
        // Pas d'animation hors d'un geste : à la première mesure, les lignes ne doivent pas descendre du haut.
        animateIntAsState(target, if (state.dragged == null) snap() else tween(MOVE_MILLIS), label = "row")
    }
    Layout({
        items.forEach { item ->
            key(item) {
                val index = order.indexOf(item)
                fun moveTo(target: Int) = { currentOnReorder(order.toMutableList().apply { add(target, removeAt(index)) }) }
                Box(Modifier.fillMaxWidth().onSizeChanged { state.heights[item] = it.height }) {
                    val drag = Modifier.pointerInput(item) {
                        detectVerticalDragGestures(
                            onDragStart = { state.start(item) },
                            onDragEnd = { state.drop(currentOnReorder) },
                            onDragCancel = { state.drop(currentOnReorder) },
                        ) { change, amount ->
                            change.consume()
                            state.dragBy(amount)
                        }
                    }
                    row(item, MoveHandle(drag, if (index > 0) moveTo(index - 1) else null, if (index < order.lastIndex) moveTo(index + 1) else null), index == order.lastIndex)
                }
            }
        }
    }) { rows, constraints ->
        val placed = items.zip(rows.map { it.measure(constraints.copy(minHeight = 0)) }).toMap()
        layout(constraints.maxWidth, placed.values.sumOf { it.height }) {
            var natural = 0
            order.forEach { item ->
                val element = placed.getValue(item)
                val y = when {
                    item == state.dragged -> state.dragTop.roundToInt()
                    state.dragged == null -> natural
                    else -> tops.getValue(item).value
                }
                // Celle qu'on tire passe au-dessus des autres.
                element.place(0, y, zIndex = if (item == state.dragged) 1f else 0f)
                natural += element.height
            }
        }
    }
}

/** L'ordre pendant un geste, et la ligne tirée. */
@Stable
private class ReorderState<T : Any>(private val coroutines: CoroutineScope) {
    var order by mutableStateOf(emptyList<T>())
        private set
    var dragged by mutableStateOf<T?>(null)
        private set
    val heights = mutableStateMapOf<T, Int>()

    /** Écrit tout de suite : le premier déplacement arrive dans le même événement que le début du geste. */
    var dragTop by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null

    private var given = emptyList<T>()

    /** Un nouvel ordre venu de l'écran remplace celui d'ici, sauf pendant un geste. */
    fun sync(items: List<T>) {
        if (items == given && order.isNotEmpty()) return
        if (dragged != null && items.toSet() == order.toSet()) return
        given = items
        order = items
    }

    fun topOf(item: T): Int = order.takeWhile { it != item }.sumOf { heights[it] ?: 0 }

    fun start(item: T) {
        settling?.cancel()
        dragTop = topOf(item).toFloat()
        dragged = item
    }

    fun dragBy(amount: Float) {
        val item = dragged ?: return
        val height = heights[item] ?: return
        val top = (dragTop + amount).coerceIn(0f, (heights.values.sum() - height).toFloat())
        dragTop = top
        // Elle prend la place d'une voisine dès qu'elle en a passé le milieu.
        val index = order.indexOf(item)
        val next = order.getOrNull(index + 1)
        val previous = order.getOrNull(index - 1)
        when {
            next != null && top + height > topOf(next) + heights.getValue(next) / 2 -> swap(index, index + 1)
            previous != null && top < topOf(previous) + heights.getValue(previous) / 2 -> swap(index, index - 1)
        }
    }

    fun drop(onReorder: (List<T>) -> Unit) {
        val item = dragged ?: return
        if (order != given) onReorder(order)
        settling = coroutines.launch {
            animate(dragTop, topOf(item).toFloat(), animationSpec = tween(MOVE_MILLIS)) { value, _ -> dragTop = value }
            dragged = null
        }
    }

    private fun swap(from: Int, to: Int) {
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
}
