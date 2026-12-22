package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/** Les tailles d'un avatar : le rond, et son initiale (en dp, pour ne pas grandir avec le texte). */
internal enum class AvatarSize(val diameter: Dp, val initial: Dp) {
    Tiny(26.dp, 10.dp),
    Small(32.dp, 12.dp),
    Medium(40.dp, 16.dp),
}

/** La majuscule de la première lettre. Deux `Char` pour un emoji, comme une paire de substitution en .NET. */
internal fun initialOf(name: String): String =
    name.take(if (name.firstOrNull()?.isHighSurrogate() == true) 2 else 1).uppercase()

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
    val ring = Serelina.colors.text
    // La taille de l'initiale doit tenir dans le rond : `toSp` annule la taille de texte du téléphone.
    val fontSize = with(LocalDensity.current) { size.initial.toSp() }
    Box(
        modifier
            .clearAndSetSemantics {}
            .size(size.diameter)
            .drawBehind {
                if (selected) {
                    // Le trait est centré sur son rayon : de 2 à 4 dp du bord.
                    drawCircle(ring, radius = this.size.minDimension / 2 + 3.dp.toPx(), style = Stroke(2.dp.toPx()))
                }
            }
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

/** Le choix de la personne, en tête de la feuille du +. Défile s'il y en a trop. */
@Composable
internal fun PersonPicker(
    names: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 10 entre les éléments et 4 de marge dans chacun : 18 entre deux avatars, et la place de l'anneau.
    Row(
        modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        names.forEachIndexed { index, name ->
            val selected = index == selectedIndex
            Column(
                Modifier
                    .clip(Shapes.field)
                    .selectable(selected, role = Role.RadioButton) { onSelect(index) }
                    .widthIn(min = Sizes.touch)
                    .padding(Space.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Avatar(name, selected = selected)
                Text(
                    name,
                    color = if (selected) Serelina.colors.text else Serelina.colors.text2,
                    style = if (selected) {
                        Serelina.type.caption.copy(fontWeight = FontWeight.SemiBold)
                    } else {
                        Serelina.type.caption
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

/** Pour qui l'on note, dans l'en-tête d'une feuille. */
@Composable
internal fun PersonTag(name: String, modifier: Modifier = Modifier) {
    Row(
        modifier.insetSurface(Shapes.pill).padding(start = 3.dp, top = 3.dp, end = 10.dp, bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name, size = AvatarSize.Tiny)
        Text(name, style = Serelina.type.labelStrong)
    }
}
