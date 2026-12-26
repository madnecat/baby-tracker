package fr.candelaresi.serelina.ui.trends.customize

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.ui.trends.TrendKind

/** Les graphiques affichés, dans leur ordre, et ceux qui restent disponibles. Au moins un reste affiché : sans aucun, le serveur reprendrait ceux d'office. */
@Immutable
internal data class ShownCharts(val shown: List<TrendKind>, val available: List<TrendKind>) {
    val rest = available.filter { it !in shown }
    val canHide = shown.size > 1

    fun show(kind: TrendKind, at: Int = shown.size) = (shown - kind).let { others -> copy(shown = others.toMutableList().apply { add(at.coerceIn(0, others.size), kind) }) }

    fun hide(kind: TrendKind) = if (canHide) copy(shown = shown - kind) else this
}
