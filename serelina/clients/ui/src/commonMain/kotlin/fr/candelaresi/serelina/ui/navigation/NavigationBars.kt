package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/**
 * Téléphone : quatre onglets et le + au centre, cinq colonnes égales (Ref-Navigation, § 1).
 *
 * [faded] : la nuit, elle s'efface sous l'écran d'Aujourd'hui, sans filet ni libellés, mais reste là (planche H1.5).
 */
@Composable
internal fun TabBar(selected: Tab, onSelect: (Tab) -> Unit, onLog: () -> Unit, faded: Boolean = false, modifier: Modifier = Modifier) = OnCard {
    Row(
        modifier.fillMaxWidth().then(if (faded) Modifier.background(Serelina.colors.page.background) else Modifier.barSurface(Edge.Top))
            // Au moins 14 sous les onglets, même sans barre du système.
            .windowInsetsPadding(
                barInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).union(WindowInsets(bottom = 14.dp)),
            )
            .padding(horizontal = Space.m).padding(top = Space.xs)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { tab ->
            if (tab == Tab.Trends) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LogButton(onLog, 50.dp, iconSize = 22.dp, faded) }
            }
            StackedTab(
                tab,
                selected == tab,
                { onSelect(tab) },
                idle = Serelina.colors.text3,
                Modifier.weight(1f).heightIn(min = 64.dp),
                faded = faded,
            )
        }
    }
}

/** Pliant ouvert, tablette en portrait : le + en haut, les onglets dessous (Ref-Navigation, § 2). [night] : le + n'est qu'un contour. */
@Composable
internal fun NavRail(selected: Tab, onSelect: (Tab) -> Unit, onLog: () -> Unit, night: Boolean = false, modifier: Modifier = Modifier) = OnCard {
    Column(
        modifier.fillMaxHeight().barSurface(Edge.End)
            .windowInsetsPadding(barInsets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .width(NavigationKind.Rail.width)
            .verticalScroll(rememberScrollState())
            .padding(vertical = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        // Avec les 4 au-dessus de l'icône, 32 entre le + et le premier onglet.
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        LogButton(onLog, 56.dp, iconSize = 24.dp, night)
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
            Tab.entries.forEach { tab ->
                StackedTab(
                    tab,
                    selected == tab,
                    { onSelect(tab) },
                    idle = Serelina.colors.text2,
                    Modifier.width(80.dp),
                    veil = true,
                )
            }
        }
    }
}

/** Le + rond de la barre d'onglets et du rail. [outlined] : la nuit, un disque Crème éblouirait. */
@Composable
private fun LogButton(onClick: () -> Unit, size: Dp, iconSize: Dp, outlined: Boolean) {
    val label = stringResource(Res.string.action_log)
    val color = if (outlined) Serelina.colors.text2 else Serelina.colors.onPrimary
    CompositionLocalProvider(LocalContentColor provides color) {
        Box(
            Modifier.size(size).clip(Shapes.pill)
                .clickable(role = Role.Button, onClick = onClick)
                .then(if (outlined) Modifier.border(Sizes.buttonLine, Serelina.colors.text3, Shapes.pill) else Modifier.background(Serelina.colors.primary))
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { Icon(Res.drawable.ic_plus, label = null, size = iconSize) }
    }
}
