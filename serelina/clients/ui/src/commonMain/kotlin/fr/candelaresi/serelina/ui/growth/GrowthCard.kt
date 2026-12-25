package fr.candelaresi.serelina.ui.growth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.growth_latest
import fr.candelaresi.serelina.ui.resources.growth_none
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.trends.TrendKind
import org.jetbrains.compose.resources.stringResource

/** La croissance dans la liste des Tendances (planche H4.12) : la dernière mesure, et « + mesure » sans passer par l'écran. */
@Composable
internal fun GrowthCard(session: GrowthSession, onOpen: () -> Unit, onAdd: () -> Unit) {
    val growth by session.reader.growth.collectAsState()
    Card(Modifier.fillMaxWidth(), onOpen) {
        CardHeader(stringResource(TrendKind.Growth.label)) { CardLink() }
        val measurements = growth.value?.measurements
        if (measurements == null) {
            // Rien encore : la carte s'ouvre quand même, l'écran dira pourquoi.
            CardLabel(growth.problem?.let { problemText(it) }.orEmpty())
            return@Card
        }
        val latest = measurements.lastOrNull()
        if (latest != null) Text(valuesText(latest), style = Serelina.type.figure)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (latest == null) Text(stringResource(Res.string.growth_none), style = Serelina.type.title)
                else CardLabel(stringResource(Res.string.growth_latest, measureDay(latest.date)))
            }
            if (growth.value?.birthDate != null) AddMeasure(onAdd)
        }
    }
}
