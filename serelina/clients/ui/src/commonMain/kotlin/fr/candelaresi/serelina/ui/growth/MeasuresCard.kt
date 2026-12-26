package fr.candelaresi.serelina.ui.growth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.growth_add
import fr.candelaresi.serelina.ui.resources.growth_add_spoken
import fr.candelaresi.serelina.ui.resources.growth_empty
import fr.candelaresi.serelina.ui.resources.growth_measures
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.dayText
import org.jetbrains.compose.resources.stringResource

/** Toutes les mesures, la dernière en tête. En toucher une la corrige. */
@Composable
internal fun MeasuresCard(growth: GrowthResponse, onAdd: () -> Unit, onOpen: (GrowthMeasurementResponse) -> Unit) = ListCard(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.growth_measures), Modifier.weight(1f), style = Serelina.type.title)
        AddMeasure(onAdd)
    }
    if (growth.measurements.isEmpty()) return@ListCard Box(Modifier.padding(bottom = Space.m)) { CardHint(stringResource(Res.string.growth_empty)) }
    growth.measurements.asReversed().forEachIndexed { index, measurement ->
        ListRow(valuesText(measurement), detail = dayText(measurement.date), divider = index < growth.measurements.lastIndex) { onOpen(measurement) }
    }
}

/** « + mesure ». */
@Composable
internal fun AddMeasure(onClick: () -> Unit) {
    val spoken = stringResource(Res.string.growth_add_spoken)
    TextAction(stringResource(Res.string.growth_add), onClick, Modifier.semantics { contentDescription = spoken }, icon = Res.drawable.ic_plus)
}
