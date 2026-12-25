package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_baby
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.BrandColors.Cream
import fr.candelaresi.serelina.ui.theme.BrandColors.Slate
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes

/** Les tailles d'un avatar : le rond, et son initiale (en dp, pour ne pas grandir avec le texte). */
internal enum class AvatarSize(val diameter: Dp, val initial: Dp) {
    /** Qui a noté, au bout d'une ligne du Journal. */
    Author(24.dp, 9.dp),
    Tiny(26.dp, 10.dp),
    Small(32.dp, 12.dp),

    /** Dans l'en-tête d'un écran. */
    Header(34.dp, 13.dp),

    /** Dans une ligne de liste. */
    Row(36.dp, 14.dp),
    Medium(40.dp, 16.dp),

    /** Seul au milieu d'un écran : qui invite. */
    Large(64.dp, 26.dp),
}

/** La majuscule de la première lettre. Deux `Char` pour un emoji, comme une paire de substitution en .NET. */
internal fun initialOf(name: String): String =
    name.take(if (name.firstOrNull()?.isHighSurrogate() == true) 2 else 1).uppercase()

/** Le rond d'une personne : son initiale, ou une icône si elle n'a pas encore de prénom. Voir l'autre [Avatar]. */
@Composable
internal fun Avatar(person: ShownPerson, modifier: Modifier = Modifier, size: AvatarSize = AvatarSize.Medium, selected: Boolean = false) {
    if (!person.unnamed) return Avatar(person.name, modifier, size, selected)
    val color = Serelina.colors.text2
    Box(
        modifier.clearAndSetSemantics {}.size(size.diameter).selectionRing(selected).border(Sizes.buttonLine, color, Shapes.pill),
        contentAlignment = Alignment.Center,
    ) { Icon(Res.drawable.ic_baby, label = null, size = size.diameter * 0.55f, color = color) }
}

/** Une personne telle qu'on la montre. [unnamed] : un enfant à venir sans prénom ; une icône remplace son initiale. */
@Immutable
internal data class ShownPerson(val name: String, val unnamed: Boolean = false)

/**
 * Le rond d'une personne. Ardoise et Crème dans tous les thèmes : exception à la règle des rôles, d'où
 * [BrandColors]. Décoratif : le prénom est écrit à côté, ou porté par l'appelant.
 *
 * L'anneau de [selected] déborde de 4 dp sans prendre de place : à l'appelant de ne pas le rogner.
 */
@Composable
internal fun Avatar(
    name: String,
    modifier: Modifier = Modifier,
    size: AvatarSize = AvatarSize.Medium,
    selected: Boolean = false,
) {
    // La taille de l'initiale doit tenir dans le rond : `toSp` annule la taille de texte du téléphone.
    val fontSize = with(LocalDensity.current) { size.initial.toSp() }
    Box(
        modifier
            .clearAndSetSemantics {}
            .size(size.diameter)
            .selectionRing(selected)
            .background(BrandColors.Slate, Shapes.pill),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initialOf(name),
            color = BrandColors.Cream,
            style = Serelina.type.title.copy(fontSize = fontSize, lineHeight = fontSize),
        )
    }
}

@Composable
private fun Modifier.selectionRing(selected: Boolean): Modifier {
    if (!selected) return this
    val ring = Serelina.colors.text
    // Le trait est centré sur son rayon : de 2 à 4 dp du bord.
    return drawBehind { drawCircle(ring, radius = size.minDimension / 2 + 3.dp.toPx(), style = Stroke(2.dp.toPx())) }
}
