package fr.candelaresi.serelina.ui.provisional

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.pressArea
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.ic_settings
import fr.candelaresi.serelina.ui.showcase.GroupLabel
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.client.call.body

/** « Afficher » (planche H1.12), sans les âges : enfants, parents, puis Réglages. Un aidant ne voit que les enfants. */
@Composable
internal fun PeopleMenu(household: ProvisionalHousehold, shown: String, caregiver: Boolean, onPerson: (String) -> Unit, onSettings: () -> Unit) {
    GroupLabel("Enfants")
    household.children.forEach { PersonRow(it, it == shown, onPerson) }
    if (!caregiver) {
        GroupLabel("Parents")
        household.parents.forEach { PersonRow(it, it == shown, onPerson) }
    }
    ListRow("Réglages", icon = Res.drawable.ic_settings, onClick = onSettings)
}

@Composable
private fun PersonRow(name: String, selected: Boolean, onPerson: (String) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = Sizes.row)
        .pressArea(Modifier.clickable(role = Role.Button) { onPerson(name) }.semantics { this.selected = selected })
        .padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(Space.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    Avatar(name, selected = selected)
    Text(name, Modifier.weight(1f), style = Serelina.type.body)
    if (selected) Icon(Res.drawable.ic_check, label = null, size = 20.dp)
}
