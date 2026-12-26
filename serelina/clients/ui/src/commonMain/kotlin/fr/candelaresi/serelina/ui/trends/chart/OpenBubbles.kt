package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Les graphiques à l'écran, pour fermer leurs bulles : en touchant ailleurs, ou en faisant défiler la page. */
internal class OpenBubbles : NestedScrollConnection {
    private val charts = mutableSetOf<ChartTouch>()

    fun add(chart: ChartTouch) {
        charts += chart
    }

    fun remove(chart: ChartTouch) {
        charts -= chart
    }

    /** Le graphique touché garde la sienne : un appui sur la même barre la ferme, sur une autre la déplace. */
    fun touched() = charts.forEach { if (!it.held) it.pinned = null }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y != 0f) charts.forEach { it.pinned = null }
        // Rien de pris : la page défile comme d'habitude.
        return Offset.Zero
    }
}

internal val LocalOpenBubbles = staticCompositionLocalOf { OpenBubbles() }

/** Autour de tous les onglets, barre comprise : « ailleurs » est partout. */
@Composable
internal fun BubbleArea(content: @Composable () -> Unit) {
    val bubbles = remember { OpenBubbles() }
    val touches = Modifier.pointerInput(bubbles) {
        awaitEachGesture {
            // Après les graphiques, qui ont déjà dit si le doigt est chez eux.
            awaitFirstDown(requireUnconsumed = false, PointerEventPass.Final)
            bubbles.touched()
        }
    }
    CompositionLocalProvider(LocalOpenBubbles provides bubbles) { Box(touches.nestedScroll(bubbles)) { content() } }
}
