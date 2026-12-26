package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.pressArea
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
import org.jetbrains.compose.resources.stringResource

/** « 04:17 1 min 03 · écart 5 min · forte › », de la plus récente à la plus ancienne (planche H8.4). Chacune ouvre son détail, comme au Journal. */
@Composable
internal fun ContractionList(contractions: List<ContractionResponse>, onOpen: (ContractionResponse) -> Unit) {
    if (contractions.isEmpty()) return
    ListCard {
        contractions.asReversed().forEachIndexed { index, contraction ->
            if (index > 0) ListDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = Sizes.row).pressArea(Modifier.clickable(role = Role.Button) { onOpen(contraction) }).padding(vertical = Space.s),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Text(listTime(contraction.start), Modifier.widthIn(min = 40.dp), color = Serelina.colors.text2, style = Serelina.type.label.tabular(), softWrap = false)
                Text(detailOf(contraction), Modifier.weight(1f), style = Serelina.type.body)
                CardLink()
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
