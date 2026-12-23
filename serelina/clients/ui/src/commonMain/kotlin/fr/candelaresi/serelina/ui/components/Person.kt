package fr.candelaresi.serelina.ui.components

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
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_house
import fr.candelaresi.serelina.ui.resources.owner_household
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** Le choix de la personne, en tête de la feuille du +. Défile s'il y en a trop. */
@Composable
internal fun PersonPicker(
    persons: List<ShownPerson>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 10 entre les éléments et 4 de marge dans chacun : 18 entre deux avatars, et la place de l'anneau.
    Row(
        modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        persons.forEachIndexed { index, person ->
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
                Avatar(person, selected = selected)
                Text(
                    person.name,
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

/** À qui appartient ce qu'on note : une personne, ou tout le foyer (une poche de lait). */
@Immutable
internal sealed interface Owner {
    data class Person(val shown: ShownPerson) : Owner
    data object Household : Owner
}

/** Pour qui l'on note, dans l'en-tête d'une feuille. */
@Composable
internal fun OwnerTag(owner: Owner, modifier: Modifier = Modifier) = when (owner) {
    is Owner.Person -> PersonTag(owner.shown, modifier)
    Owner.Household -> Tag(stringResource(Res.string.owner_household), modifier) {
        Box(Modifier.size(AvatarSize.Tiny.diameter), Alignment.Center) { Icon(Res.drawable.ic_house, label = null, size = Sizes.iconSmall) }
    }
}

/** Une personne et son rond. [text] : ce qui est écrit à côté. */
@Composable
internal fun PersonTag(person: ShownPerson, modifier: Modifier = Modifier, text: String = person.name) =
    Tag(text, modifier) { Avatar(person, size = AvatarSize.Tiny) }

@Composable
private fun Tag(text: String, modifier: Modifier, mark: @Composable () -> Unit) = Row(
    modifier.insetSurface(Shapes.pill).padding(start = 3.dp, top = 3.dp, end = 10.dp, bottom = 3.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    mark()
    Text(text, style = Serelina.type.labelStrong)
}
