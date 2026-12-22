package fr.candelaresi.serelina.ui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.allDrawableResources
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

@Composable
internal fun TypeSection() = Section("Typographie") {
    val type = Serelina.type
    listOf(
        "Aujourd’hui" to type.screenTitle,
        "18:42" to type.timer,
        "42:10" to type.timerSmall,
        "38,1" to type.wheelValue,
        "vers 14 h 20" to type.figure,
        "27 min" to type.figureSmall,
        "Feuille" to type.sheetTitle,
        "Titre · 27 min" to type.title,
        "Texte courant · il y a 1 h 10" to type.body,
        "Bouton" to type.button,
        "Libellé" to type.label,
        "Libellé fort" to type.labelStrong,
        "légende · 6 h" to type.caption,
    ).forEach { (sample, style) -> Text(sample, style = style) }
}

@Composable
internal fun ColorsSection() = Section("Couleurs du thème") {
    val colors = Serelina.colors
    listOf(
        "fond" to colors.page.background,
        "carte" to colors.card.background,
        "texte" to colors.text,
        "texte-2" to colors.text2,
        "texte-3" to colors.text3,
        "filet" to colors.line,
        "bouton" to colors.primary,
        "alerte" to colors.alert,
        "sommeil" to colors.data.sleep,
        "repas" to colors.data.feeding,
        "biberon" to colors.data.bottle,
        "couche" to colors.data.diaper,
        "sortie" to colors.data.outing,
    ).forEach { (name, color) ->
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(Space.xxl).background(color, Shapes.small)
                    .border(Sizes.hairline, colors.line, Shapes.small),
            )
            Text(name)
        }
    }
}

@Composable
internal fun IconsSection() = Section("Icônes") {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.l),
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        // `ic_` : les icônes de l'interface, sans le logo.
        Res.allDrawableResources.filterKeys { it.startsWith("ic_") }.forEach { (name, icon) ->
            Icon(icon, name.removePrefix("ic_"), size = 28.dp)
        }
    }
}
