package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trend_left_share
import fr.candelaresi.serelina.ui.resources.trend_right_share
import fr.candelaresi.serelina.ui.theme.LightColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.trends.percentText
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** « G 54 % | D 46 % » : la part de chaque sein, sur une seule barre (planche Ref-Graphiques). */
@Composable
internal fun SidesBar(leftPercent: Double) = Row(Modifier.fillMaxWidth().height(28.dp).clip(Shapes.small), Arrangement.spacedBy(2.dp)) {
    val left = leftPercent.roundToInt()
    Share(stringResource(Res.string.trend_left_share, percentText(left.toDouble())), left, Alignment.CenterStart)
    Share(stringResource(Res.string.trend_right_share, percentText(100.0 - left)), 100 - left, Alignment.CenterEnd)
}

/** Trop étroite pour son texte, une part ne garde que sa couleur : le chiffre est aussi dans le détail. */
@Composable
private fun RowScope.Share(text: String, percent: Int, alignment: Alignment) {
    if (percent == 0) return
    val color = Serelina.colors.data.feeding
    Box(Modifier.weight(percent.toFloat()).fillMaxHeight().background(color).padding(horizontal = 10.dp), alignment) {
        // Sur le Sable, seul l'Indigo se lit, en clair comme en sombre.
        if (percent >= MIN_SHOWN) Text(text, color = LightColors.text, style = Serelina.type.labelStrong, maxLines = 1, softWrap = false)
    }
}

private const val MIN_SHOWN = 20
