package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.app_name
import fr.candelaresi.serelina.ui.resources.ic_chevrons_up_down
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.resources.person_block_hint
import fr.candelaresi.serelina.ui.resources.person_switch
import fr.candelaresi.serelina.ui.resources.wordmark_cream
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Icon as MaterialIcon

/** Tablette en paysage, ordinateur : « + Noter », les onglets, le minuteur, puis la personne affichée en bas. */
@Composable
internal fun Sidebar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    onLog: () -> Unit,
    person: String,
    onPerson: () -> Unit,
    modifier: Modifier = Modifier,
    timers: @Composable () -> Unit,
) = OnCard {
    Column(
        modifier.fillMaxHeight().barSurface(Edge.End)
            .windowInsetsPadding(barInsets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .width(NavigationKind.Sidebar.width)
            .padding(horizontal = Space.l),
    ) {
        // Sur un écran bas, tout défile sauf la personne, qui reste sous le pouce.
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 28.dp, bottom = Space.l),
            Arrangement.spacedBy(Space.l),
        ) {
            Box(Modifier.height(26.dp).padding(start = 14.dp), contentAlignment = Alignment.Center) {
                MaterialIcon(
                    painterResource(Res.drawable.wordmark_cream),
                    stringResource(Res.string.app_name),
                    Modifier.height(10.dp),
                    tint = Serelina.colors.text,
                )
            }
            PrimaryButton(
                stringResource(Res.string.action_log),
                onLog,
                Modifier.fillMaxWidth(),
                size = ButtonSize.Step,
                icon = Res.drawable.ic_plus,
            )
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(Space.xs)) {
                Tab.entries.forEach { tab -> RowTab(tab, selected == tab, { onSelect(tab) }) }
            }
            timers()
        }
        PersonBlock(person, onPerson)
    }
}

/** La personne affichée, en bas de la barre latérale : elle remplace l'avatar en haut des écrans. */
@Composable
private fun PersonBlock(name: String, onClick: () -> Unit) {
    val label = stringResource(Res.string.person_switch, name)
    ListDivider()
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.s).clip(Shapes.field)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(Space.s),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name, size = AvatarSize.Row)
        Column(Modifier.weight(1f)) {
            Text(name, style = Serelina.type.button, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(Res.string.person_block_hint), color = Serelina.colors.text2, style = Serelina.type.caption)
        }
        Icon(Res.drawable.ic_chevrons_up_down, label = null, size = 18.dp, color = Serelina.colors.text2)
    }
}
