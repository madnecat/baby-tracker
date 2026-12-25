package fr.candelaresi.serelina.ui.trends.customize

import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import fr.candelaresi.serelina.ui.trends.TrendKind
import kotlin.math.roundToInt

/**
 * Un graphique qu'on tire d'une colonne à l'autre. Le geste est suivi par le tableau entier, et non par la poignée : la
 * ligne change de colonne pendant le geste, et sa poignée avec elle.
 */
@Stable
internal class BoardDrag {
    var charts = ShownCharts(emptyList(), emptyList())
    var onChange: (ShownCharts) -> Unit = {}

    // Où sont les choses, pour savoir ce qu'on touche. Lues pendant un geste seulement : pas d'état observé.
    var board: LayoutCoordinates? = null
    var rest: LayoutCoordinates? = null
    val handles = mutableMapOf<TrendKind, LayoutCoordinates>()
    val rows = mutableMapOf<TrendKind, LayoutCoordinates>()

    var kind by mutableStateOf<TrendKind?>(null)
        private set

    /** Ce que donnerait le lâcher. `null` : aucun geste. */
    var preview by mutableStateOf<ShownCharts?>(null)
        private set
    var heldAt by mutableStateOf(IntOffset.Zero)
        private set
    var heldWidth = 0
        private set
    private var grabbed = Offset.Zero

    /** Prend le graphique dont la poignée est sous [at]. Faux : il n'y en a pas. */
    fun start(at: Offset): Boolean {
        val taken = handles.keys.find { boundsOf(handles[it])?.contains(at) == true } ?: return false
        val row = boundsOf(rows[taken]) ?: return false
        kind = taken
        preview = charts
        grabbed = at - row.topLeft
        heldWidth = row.width.roundToInt()
        heldAt = row.topLeft.round()
        return true
    }

    fun moveTo(at: Offset) {
        val held = kind ?: return
        heldAt = (at - grabbed).round()
        val left = boundsOf(rest)?.left ?: return
        preview = if (at.x >= left) charts.hide(held) else {
            val above = charts.shown.count { it != held && (boundsOf(rows[it])?.center?.y ?: Float.MAX_VALUE) < at.y }
            charts.show(held, above)
        }
    }

    fun drop() {
        preview?.let(onChange)
        cancel()
    }

    fun cancel() {
        kind = null
        preview = null
    }

    private fun boundsOf(place: LayoutCoordinates?): Rect? {
        val board = board?.takeIf { it.isAttached } ?: return null
        return place?.takeIf { it.isAttached }?.let { board.localBoundingBoxOf(it, clipBounds = false) }
    }
}

/** Tirer une poignée, au doigt ou à la souris. Ailleurs, la page défile. */
internal fun Modifier.boardDrags(board: BoardDrag): Modifier = pointerInput(board) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!board.start(down.position)) return@awaitEachGesture
        down.consume()
        val finished = drag(down.id) {
            it.consume()
            board.moveTo(it.position)
        }
        if (finished) board.drop() else board.cancel()
    }
}
