package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes

/** Les barres du système et l'encoche, sans le clavier : une barre d'onglets ne monte pas avec lui. */
internal val barInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** Le bord où une barre a son filet, en clair : elle s'y distingue de l'écran, de la même couleur. */
internal enum class Edge { Top, Start, End }

/** Le fond d'une barre ou d'un panneau : celui d'une carte, avec un filet d'un seul côté. */
@Composable
internal fun Modifier.barSurface(edge: Edge): Modifier {
    val card = Serelina.colors.card
    val outline = card.outline
    return background(card.background).drawWithContent {
        drawContent()
        if (outline == null) return@drawWithContent
        val line = Sizes.hairline.toPx()
        when (edge) {
            Edge.Top -> drawRect(outline, size = Size(size.width, line))
            Edge.Start -> drawRect(outline, size = Size(line, size.height))
            Edge.End -> drawRect(outline, Offset(size.width - line, 0f), Size(line, size.height))
        }
    }
}
