package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.contract.ContractionWindowResponse
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.components.Counters
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ago
import fr.candelaresi.serelina.ui.resources.contractions_blocks
import fr.candelaresi.serelina.ui.resources.contractions_duration
import fr.candelaresi.serelina.ui.resources.contractions_gap
import fr.candelaresi.serelina.ui.resources.contractions_now
import fr.candelaresi.serelina.ui.resources.contractions_sentence
import fr.candelaresi.serelina.ui.resources.contractions_sentence_since
import fr.candelaresi.serelina.ui.resources.count_contractions
import fr.candelaresi.serelina.ui.resources.duration_minutes
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Une contraction d'une minute, sur deux heures, ferait un trait de 2 : elle doit encore se voir. */
private val ThinnestBlock = 3.dp

/** La dernière heure, ou les deux dernières (planche H8.4) : ses chiffres, sa frise, et une phrase à dire telle quelle. */
@Composable
internal fun WindowCard(window: ContractionWindowResponse, series: ContractionSeriesResponse, shown: List<ContractionResponse>, now: Instant) = Card(Modifier.fillMaxWidth()) {
    WindowCounters(window)
    val length = window.minutes.minutes
    val sentence = sentenceOf(window, series.start, shown.lastOrNull()?.start, now)
    // Sans description : la phrase et la liste disent déjà tout.
    Strip(shown, now, length, Modifier.fillMaxWidth().height(48.dp))
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        StripLabel(ago(length, length))
        StripLabel(ago(length / 2, length))
        Text(stringResource(Res.string.contractions_now), style = Serelina.type.caption)
    }
    if (sentence != null) Text(sentence, style = Serelina.type.body)
    if (shown.isNotEmpty()) Text(stringResource(Res.string.contractions_blocks), color = Serelina.colors.text2, style = Serelina.type.caption)
}

/** « 10 contractions · 5 min 30 écart moyen · 1 min durée moyenne ». Un tiret : pas assez de contractions pour une moyenne. */
@Composable
internal fun WindowCounters(window: ContractionWindowResponse) = Counters(
    Counter("${window.count}", pluralStringResource(Res.plurals.count_contractions, window.count)),
    Counter(window.meanGapSeconds?.seconds?.about().orDash(), stringResource(Res.string.contractions_gap)),
    Counter(window.meanDurationSeconds?.seconds?.toFiveSeconds().orDash(), stringResource(Res.string.contractions_duration)),
    large = true,
    firstWeight = 0.8f,
)

@Composable
private fun Duration?.orDash(): String = this?.let { preciseDurationText(it) } ?: "–"

/**
 * « Toutes les 5 min environ, 1 min chacune, depuis 1 h. » Une série plus courte que la fenêtre dit depuis
 * quand elle dure. Rien si la dernière est loin : « toutes les 5 min » ne serait plus vrai.
 */
@Composable
private fun sentenceOf(window: ContractionWindowResponse, seriesStart: Instant, last: Instant?, now: Instant): String? {
    val gap = window.meanGapSeconds?.seconds ?: return null
    val length = window.meanDurationSeconds?.seconds ?: return null
    if (last == null || now - last > gap * 2) return null
    val texts = arrayOf(preciseDurationText(gap.about()), preciseDurationText(length.toFiveSeconds()))
    return if (seriesStart > now - window.minutes.minutes) stringResource(Res.string.contractions_sentence_since, *texts, listTime(seriesStart))
    else stringResource(Res.string.contractions_sentence, *texts, durationText(window.minutes.minutes))
}

@Composable
private fun StripLabel(text: String) = Text(text, color = Serelina.colors.text2, style = Serelina.type.caption)

/** Dans la même unité sur toute la frise ([length]) : « il y a 60 min » à côté de « il y a 30 min », « il y a 2 h » à côté de « il y a 1 h ». */
@Composable
private fun ago(time: Duration, length: Duration): String =
    stringResource(Res.string.ago, if (length <= 1.hours) stringResource(Res.string.duration_minutes, time.inWholeMinutes) else durationText(time))

/** Chaque bloc est une contraction, à sa place dans [length] ; sa largeur est sa durée. Le trait de droite : maintenant. */
@Composable
private fun Strip(shown: List<ContractionResponse>, now: Instant, length: Duration, modifier: Modifier) {
    val color = Serelina.colors.data.other
    val line = Serelina.colors.line
    Canvas(modifier) {
        val inset = 4.dp.toPx()
        drawRoundRect(line, Offset(0f, inset), Size(size.width, size.height - 2 * inset), CornerRadius(10.dp.toPx()), Stroke(Sizes.hairline.toPx()))
        fun x(time: Instant) = (1 - ((now - time) / length).toFloat()).coerceIn(0f, 1f) * size.width
        val top = 12.dp.toPx()
        for (contraction in shown) {
            val from = x(contraction.start)
            val width = maxOf(x(contraction.end ?: now) - from, ThinnestBlock.toPx())
            // Celle qui commence tout juste reste dans la frise.
            drawRoundRect(color, Offset(minOf(from, size.width - width), top), Size(width, size.height - 2 * top), CornerRadius(minOf(width / 2, 2.5.dp.toPx())))
        }
        val thick = 2.dp.toPx()
        drawRect(color, Offset(size.width - thick, 0f), Size(thick, size.height))
    }
}
