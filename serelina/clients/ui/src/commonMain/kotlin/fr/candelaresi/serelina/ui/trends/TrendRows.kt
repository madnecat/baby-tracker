package fr.candelaresi.serelina.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.MenuInset
import fr.candelaresi.serelina.ui.components.cardSurface
import fr.candelaresi.serelina.ui.components.menuPressArea
import fr.candelaresi.serelina.ui.growth.growthHeadline
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.nochild_trends_text
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import org.jetbrains.compose.resources.stringResource

/** En large, à gauche du graphique : une ligne par chiffre. */
@Composable
internal fun TrendRows(trends: Trends, session: TrendsSession, opened: TrendKind?, doors: TrendsDoors) {
    SuggestionPlace(trends, session)
    if (trends.charts.isEmpty()) return CardHint(stringResource(Res.string.nochild_trends_text))
    OnCard {
        Column(Modifier.fillMaxWidth().cardSurface(Shapes.card).padding(MenuInset), Arrangement.spacedBy(2.dp)) {
            trends.charts.forEach { data ->
                val headline = if (data.kind == TrendKind.Growth) growthHeadline(session.growth) else headlineOf(data)
                TrendRow(stringResource(data.kind.label), headline, selected = data.kind == opened) { doors.onOpen(data.kind) }
            }
        }
    }
    CustomizeRow(trends, doors.onCustomize)
}

@Composable
private fun TrendRow(label: String, headline: Headline, selected: Boolean, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth()
        .menuPressArea(
            Modifier.clickable(role = Role.Button, onClick = onClick)
                .then(if (selected) Modifier.background(Serelina.colors.selected).semantics { this.selected = true } else Modifier),
        )
        .padding(vertical = 10.dp),
    Arrangement.spacedBy(2.dp),
) {
    CardHeader(label) { CardLink() }
    if (headline.value != null) Text(headline.value, style = Serelina.type.sheetTitle)
    CardLabel(headline.text)
}
