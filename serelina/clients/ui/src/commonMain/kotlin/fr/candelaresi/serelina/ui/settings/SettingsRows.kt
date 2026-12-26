package fr.candelaresi.serelina.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Appear
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Disappear
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.Waiting
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.navigation.isBeside
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

// Les lignes communes aux écrans des Réglages.

/** Un groupe de lignes, son nom au-dessus. */
@Composable
internal fun SettingsGroup(title: String, rows: @Composable ColumnScope.() -> Unit) {
    GroupName(title, Modifier.padding(start = Space.xs, top = Space.s))
    ListCard(content = rows)
}

/** La ligne d'un réglage. [onOpen] : avant de l'ouvrir. */
@Composable
internal fun SettingRow(
    place: SettingsPlace,
    kind: SettingKind,
    icon: DrawableResource,
    text: String = stringResource(kind.title),
    value: String? = null,
    detail: String? = null,
    divider: Boolean = true,
    destructive: Boolean = false,
    onOpen: () -> Unit = {},
) {
    val screen = Screen.Setting(kind)
    ListRow(text, detail = detail, value = value, icon = icon, divider = divider, destructive = destructive, selected = place.navigator.isBeside(screen)) {
        onOpen()
        place.navigator.choose(screen)
    }
}

/** Une ligne qui agit tout de suite, sans mener ailleurs : pas de chevron. */
@Composable
internal fun InstantRow(action: AccountAction, text: String, icon: DrawableResource, divider: Boolean = false) = ListRow(
    text,
    icon = icon,
    divider = divider,
    end = if (action.sending) ({ Waiting(busy = true) { Spacer(Modifier.size(20.dp)) } }) else null,
    chevron = false,
) { action.run() }

/** Une ligne qui ouvre [address] : une page du navigateur, ou un e-mail. */
@Composable
internal fun LinkRow(text: String, icon: DrawableResource, address: String, detail: String? = null, divider: Boolean = false) {
    val links = LocalUriHandler.current
    ListRow(text, detail = detail, icon = icon, divider = divider) {
        try {
            links.openUri(address)
        } catch (_: IllegalArgumentException) {
            // Un appareil sans navigateur ou sans messagerie : rien à ouvrir, et pas de quoi arrêter l'app.
        }
    }
}

/** Une ligne d'une [ListCard] qui se déplie sur [content]. */
@Composable
internal fun Unfolding(text: String, detail: String? = null, icon: DrawableResource? = null, divider: Boolean = false, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ListRow(text, detail = detail, icon = icon, divider = divider && !open, expanded = open) { open = !open }
    AnimatedVisibility(open, enter = Appear, exit = Disappear) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.padding(bottom = Space.m)) { content() }
            if (divider) ListDivider()
        }
    }
}

/** Une précision sous un réglage : une icône et le texte, sans cadre. */
@Composable
internal fun HintLine(text: String, icon: DrawableResource = Res.drawable.ic_info) = Row(Modifier.padding(horizontal = Space.xs), Arrangement.spacedBy(Space.s)) {
    Icon(icon, label = null, size = Sizes.iconSmall, color = Serelina.colors.text2)
    CardLabel(text)
}
