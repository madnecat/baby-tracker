package fr.candelaresi.serelina.ui.growth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.growth.chart.GrowthChart
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trend_growth_detail
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentDay
import fr.candelaresi.serelina.ui.trends.ListHeight
import fr.candelaresi.serelina.ui.trends.TrendKind
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** La croissance dans la liste des Tendances (planche H4.12) : la dernière mesure, sa courbe, et « + mesure » sans passer par l'écran. */
@Composable
internal fun GrowthCard(session: GrowthSession, onOpen: () -> Unit, onAdd: () -> Unit) {
    val growth by session.reader.growth.collectAsState()
    Card(Modifier.fillMaxWidth(), onOpen) {
        CardHeader(stringResource(TrendKind.Growth.label)) { CardLink() }
        val known = growth.value
        if (known == null) {
            // Rien encore : la carte s'ouvre quand même, l'écran dira pourquoi.
            CardLabel(growth.problem?.let { problemText(it) }.orEmpty())
            return@Card
        }
        val latest = latestHeadline(known)
        // Le bouton à côté des deux lignes : dessous, sa hauteur de doigt laissait un vide dans la carte.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (latest.value == null) Text(latest.text, style = Serelina.type.title) else {
                    Text(latest.value, style = Serelina.type.figure)
                    CardLabel(latest.text)
                }
            }
            if (known.birthDate != null) AddMeasure(onAdd)
        }
        SmallCurve(known)
    }
}

/** La courbe du poids, sinon de ce qui a été mesuré. */
@Composable
private fun SmallCurve(growth: GrowthResponse) {
    val kind = MeasureKind.entries.find { it.latest(growth) != null } ?: return
    val birth = growth.birthDate?.let(LocalDate::parse) ?: return
    // Dessinée, et déjà dite par le chiffre au-dessus.
    Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(Space.xs)) {
        GrowthChart(kind, growth, ageInMonths(birth, currentDay()), ListHeight, small = true)
        val curves = stringResource(Res.string.trend_growth_detail).takeIf { growth.curves != null }
        Text(listOfNotNull(stringResource(kind.label), curves).joinToString(SEPARATOR), color = Serelina.colors.text2, style = Serelina.type.caption)
    }
}
