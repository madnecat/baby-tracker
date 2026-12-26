package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.journal.lane.drawDiamond
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/** Une couleur d'un graphique et son nom. [outlined] : en contour, comme sa barre. [diamond] : un losange, comme une prise de médicament. */
@Immutable
internal class LegendMark(val text: String, val color: Color, val outlined: Boolean = false, val diamond: Boolean = false)

@Composable
internal fun Legend(marks: List<LegendMark>) {
    if (marks.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        marks.forEach { mark ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(2.dp)
                val drawing = when {
                    mark.diamond -> Modifier.drawBehind { drawDiamond(mark.color, center, 4.dp) }
                    mark.outlined -> Modifier.border(Sizes.buttonLine, mark.color, shape)
                    else -> Modifier.background(mark.color, shape)
                }
                Box(Modifier.size(10.dp).then(drawing))
                Text(mark.text, color = Serelina.colors.text2, style = Serelina.type.caption)
            }
        }
    }
}
