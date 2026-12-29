package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina

/** Entre un nombre et son unité. */
internal val UnitGap = 6.dp

/** Un nombre et son unité, sur la même ligne d'écriture. */
@Composable
internal fun ValueWithUnit(
    value: String,
    unit: String?,
    valueStyle: TextStyle,
    unitStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    Row(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(UnitGap)) {
        Text(value, Modifier.alignByBaseline(), style = valueStyle, softWrap = false)
        if (unit != null) {
            Text(
                unit,
                Modifier.alignByBaseline(),
                color = Serelina.colors.text2,
                style = unitStyle.copy(fontWeight = Serelina.type.body.fontWeight),
            )
        }
    }
}
