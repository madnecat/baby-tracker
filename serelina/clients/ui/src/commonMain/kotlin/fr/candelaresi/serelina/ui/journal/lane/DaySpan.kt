package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

/** Le temps que couvre une frise, et la place de chaque heure dedans : 0 au début, 1 à la fin. */
@Immutable
internal data class DaySpan(val from: Instant, val to: Instant) {
    val length get() = to - from

    /** Sans dépasser : une saisie commencée la veille part du bord. */
    fun at(time: Instant): Float = ((time - from) / length).toFloat().coerceIn(0f, 1f)

    fun timeAt(share: Float): Instant = from + length * share.coerceIn(0f, 1f).toDouble()
}
