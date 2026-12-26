package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.event_running
import fr.candelaresi.serelina.ui.resources.gap_one
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.tabular
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Le repère d'une contraction, en tête de sa ligne : un bloc (charte, « contraction »). */
@Composable
private fun BlockMark() = Box(Modifier.size(14.dp, 8.dp).background(Serelina.colors.data.other, RoundedCornerShape(2.dp)))

/** « 04:17 ▬ 1 min 03 · écart 5 min · forte », de la plus récente à la plus ancienne (planche H8.4). */
@Composable
internal fun ContractionList(contractions: List<ContractionResponse>) {
    if (contractions.isEmpty()) return
    ListCard {
        contractions.asReversed().forEachIndexed { index, contraction ->
            if (index > 0) ListDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = Sizes.row).padding(vertical = Space.s).semantics(mergeDescendants = true) {},
                Arrangement.spacedBy(14.dp),
                Alignment.CenterVertically,
            ) {
                Text(listTime(Instant.parse(contraction.startedAt)), Modifier.widthIn(min = 40.dp), color = Serelina.colors.text2, style = Serelina.type.label.tabular(), softWrap = false)
                BlockMark()
                Text(detailOf(contraction), Modifier.weight(1f), style = Serelina.type.body)
            }
        }
    }
}

@Composable
private fun detailOf(contraction: ContractionResponse): String = listOfNotNull(
    contraction.durationSeconds?.let { preciseDurationText(it.seconds) } ?: stringResource(Res.string.event_running),
    contraction.gapSeconds?.let { stringResource(Res.string.gap_one, preciseDurationText(it.seconds.about())) },
    Intensity.of(contraction.intensity)?.let { stringResource(it.label).lowercase() },
).joinToString(SEPARATOR)
