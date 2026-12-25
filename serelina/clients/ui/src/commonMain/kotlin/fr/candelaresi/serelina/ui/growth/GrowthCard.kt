package fr.candelaresi.serelina.ui.growth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.trends.TrendKind
import org.jetbrains.compose.resources.stringResource

/** La croissance dans la liste des Tendances (planche H4.12) : la dernière mesure, et « + mesure » sans passer par l'écran. */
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
    }
}
