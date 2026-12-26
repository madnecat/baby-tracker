package fr.candelaresi.serelina.ui.contraction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.ContractionSpreadResponse
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.gap_change
import fr.candelaresi.serelina.ui.resources.gap_one
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// Les écarts et les durées des contractions, en mots. Des faits : ni moyenne cachée, ni « plus rapprochées ».

/** « Environ » : à la minute, à la demi-minute sous 10 min (planche H8.4). */
internal fun Duration.about(): Duration = roundedTo(if (this < 10.minutes) 30.seconds else 1.minutes)

/** Pour « 11 → 5 min » : à la minute, et jamais zéro. */
internal fun Duration.toMinute(): Duration = roundedTo(1.minutes).coerceAtLeast(1.minutes)

/** La durée d'une contraction se lit à 5 s près : le doigt n'est pas plus précis. */
internal fun Duration.toFiveSeconds(): Duration = roundedTo(5.seconds)

private fun Duration.roundedTo(step: Duration): Duration = step * (this / step).roundToInt()

/** Deux valeurs dans un même texte : « 11 » et « 5 min », mais « 40 s » et « 1 min ». */
@Immutable
internal data class Span(val from: Duration, val to: Duration) {
    val single get() = from == to

    /** La même unité des deux côtés : elle ne s'écrit qu'une fois. */
    val sharesUnit get() = listOf(from, to).all { it.inWholeSeconds % 60 == 0L }
}

internal fun ContractionSpreadResponse.gapChange() = Span(firstSeconds.seconds.toMinute(), lastSeconds.seconds.toMinute())
internal fun ContractionSpreadResponse.gapRange() = Span(minSeconds.seconds.toMinute(), maxSeconds.seconds.toMinute())
internal fun ContractionSpreadResponse.lengthChange() = Span(firstSeconds.seconds.toFiveSeconds(), lastSeconds.seconds.toFiveSeconds())

/** [one] quand les deux valeurs sont la même, sinon [two]. */
@Composable
internal fun spanText(span: Span, one: StringResource, two: StringResource): String {
    val to = preciseDurationText(span.to)
    if (span.single) return stringResource(one, to)
    return stringResource(two, if (span.sharesUnit) "${span.from.inWholeMinutes}" else preciseDurationText(span.from), to)
}

/** « écart 11 → 5 min ». */
@Composable
internal fun gapChangeText(gaps: ContractionSpreadResponse): String = spanText(gaps.gapChange(), Res.string.gap_one, Res.string.gap_change)
