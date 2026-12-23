package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** La vitesse, par seconde, à partir de laquelle un geste vers le bas ferme la feuille, même court. */
private val FlickSpeed = 500.dp

/**
 * Tirer une feuille vers le bas. Lâchée au-delà de la moitié de sa hauteur, ou d'un geste rapide, elle se ferme ; sinon
 * elle remonte.
 *
 * Le geste de Material ne convient pas : si le doigt remonte d'un rien en se levant, ce qui arrive presque toujours, sa
 * feuille ne se ferme qu'à 56 du bas de l'écran, et ce seuil ne se règle pas.
 */
@Stable
internal class SheetDrag(
    private val scope: CoroutineScope,
    private val flickSpeed: Float,
    private val typing: TypingZone,
    private val onClose: () -> Unit,
) {
    /** De combien la feuille est descendue, en pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    var height = 0

    private var settling: Job? = null

    /** Ce geste a fermé le clavier : la feuille ne bouge plus jusqu'au prochain, et la saisie en cours reste. */
    private var held = false

    /** Déplace la feuille avec le doigt, et rend ce qui a servi : elle ne monte pas plus haut que sa place. */
    fun move(delta: Float): Float {
        if (delta > 0 && typing.pulledDown()) held = true
        if (held) return delta.coerceAtLeast(0f)
        settling?.cancel()
        val before = offset
        offset = (before + delta).coerceAtLeast(0f)
        return offset - before
    }

    fun release(velocity: Float) {
        held = false
        if (offset == 0f) return
        val closes = if (abs(velocity) >= flickSpeed) velocity > 0 else offset > height / 2f
        if (closes) onClose()
        settling = scope.launch {
            // Elle part à la vitesse du doigt.
            animate(
                offset,
                if (closes) height.toFloat() else 0f,
                velocity,
                spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
            ) { value, _ -> offset = value.coerceAtLeast(0f) }
        }
    }

    /** Un contenu qui défile passe avant : la feuille ne descend qu'une fois ce contenu revenu en haut. */
    val nestedScroll = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            if (available.y < 0) return Offset(0f, move(available.y))
            // Même si le contenu a encore de quoi défiler.
            if (available.y > 0 && typing.pulledDown()) held = true
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
            if (available.y > 0 && source == NestedScrollSource.UserInput) Offset(0f, move(available.y)) else Offset.Zero

        override suspend fun onPreFling(available: Velocity): Velocity {
            held = false
            if (offset == 0f) return Velocity.Zero
            release(available.y)
            return available
        }
    }
}

@Composable
internal fun rememberSheetDrag(typing: TypingZone, onClose: () -> Unit): SheetDrag {
    val scope = rememberCoroutineScope()
    val flickSpeed = with(LocalDensity.current) { FlickSpeed.toPx() }
    val currentOnClose by rememberUpdatedState(onClose)
    return remember(scope, flickSpeed, typing) { SheetDrag(scope, flickSpeed, typing) { currentOnClose() } }
}

/** À poser sur la feuille entière : elle suit le doigt, y compris quand il tire son contenu. */
internal fun Modifier.movedBy(drag: SheetDrag): Modifier =
    onSizeChanged { drag.height = it.height }
        .nestedScroll(drag.nestedScroll)
        .offset { IntOffset(0, drag.offset.roundToInt()) }

/** À poser sur l'en-tête, qui ne défile pas : on tire la feuille par sa poignée ou par son titre. */
@Composable
internal fun Modifier.drags(drag: SheetDrag): Modifier = draggable(
    rememberDraggableState { drag.move(it) },
    Orientation.Vertical,
    onDragStopped = { drag.release(it) },
)
