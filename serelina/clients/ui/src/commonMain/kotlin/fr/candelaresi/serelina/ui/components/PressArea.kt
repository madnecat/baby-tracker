package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space

/**
 * Une ligne sans fond qui se touche : le voile de l'appui, du survol et du clavier déborde de 8 de chaque côté, avec
 * des coins arrondis, au lieu de coller au texte. Le contenu, lui, ne bouge pas.
 *
 * [press] : `clickable` ou `toggleable`.
 */
internal fun Modifier.pressArea(press: Modifier) = this
    .layout { content, constraints ->
        val bleed = Space.s.roundToPx()
        val placed = content.measure(constraints.offset(horizontal = 2 * bleed))
        layout(placed.width - 2 * bleed, placed.height) { placed.place(-bleed, 0) }
    }
    .clip(Shapes.field)
    .then(press)
    .padding(horizontal = Space.s)

/** L'écart entre le bord d'un menu et le voile de ses lignes : leurs coins, 12, suivent alors ceux du menu, 20. */
internal val MenuInset = Space.s

/** Une ligne d'un menu, posé avec [MenuInset] de marge : le voile ne déborde pas, il tomberait sur le bord du menu. */
internal fun Modifier.menuPressArea(press: Modifier) = clip(Shapes.field).then(press).padding(horizontal = Space.m)
