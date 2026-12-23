package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space

/** La carte de la charte. Avec [onClick], toute la carte se touche. */
@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    OnCard {
        Column(
            modifier
                .cardSurface(Shapes.card, onClick)
                .padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s),
            content = content,
        )
    }
}

/** La carte type : un libellé, une valeur en grand, une précision. Le lecteur d'écran la lit d'un bloc. */
@Composable
internal fun SummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
) = Card(modifier.semantics(mergeDescendants = true) {}, onClick) {
    SplitRow(
        start = { Text(label, it, color = Serelina.colors.text2, style = Serelina.type.label) },
        end = note?.let { { Text(note, color = Serelina.colors.text2, style = Serelina.type.label) } },
    )
    Text(value, style = Serelina.type.figure)
    if (detail != null) Text(detail, color = Serelina.colors.text2, style = Serelina.type.label)
}

/**
 * [start] à gauche, [end] à droite ; [end] passe à la ligne quand les deux ne tiennent pas côte à côte.
 * [start] doit poser le `Modifier` reçu, qui garde l'écart entre les deux.
 */
@Composable
internal fun SplitRow(start: @Composable (Modifier) -> Unit, end: (@Composable () -> Unit)?) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        start(if (end == null) Modifier else Modifier.padding(end = Space.s))
        end?.invoke()
    }
}
