package fr.candelaresi.serelina.ui.nochild

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.FormWidth
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.barInsets
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.resources.nochild_add_child
import fr.candelaresi.serelina.ui.resources.nochild_household
import fr.candelaresi.serelina.ui.resources.nochild_invite
import fr.candelaresi.serelina.ui.resources.nochild_invite_text_short
import fr.candelaresi.serelina.ui.resources.nochild_ready
import fr.candelaresi.serelina.ui.resources.nochild_scan
import fr.candelaresi.serelina.ui.resources.nochild_title
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** La largeur d'une carte d'Aujourd'hui sur une grande fenêtre. */
internal val CardMaxWidth = 343.dp

/**
 * Un contenu qui défile, mais qui sait la place visible : de quoi le centrer tant qu'il y tient. [content] reçoit cette
 * place, marge du bas et bouton flottant ôtés.
 */
@Composable
internal fun FullHeight(content: @Composable (DpSize) -> Unit) =
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))) {
        val visible = DpSize(maxWidth, maxHeight - Space.xl - LocalScreenContext.current.bottomSpace)
        ScrollingColumn { content(visible) }
    }

/** Un onglet vide : une icône pâle, un titre, une phrase, et [buttons] dessous. */
@Composable
internal fun EmptyMessage(
    icon: DrawableResource,
    title: String,
    text: String,
    buttons: @Composable ColumnScope.() -> Unit = {},
) = Column(
    Modifier.widthIn(max = FormWidth).fillMaxWidth().padding(horizontal = Space.m),
    Arrangement.spacedBy(14.dp),
    Alignment.CenterHorizontally,
) {
    Icon(icon, label = null, size = 40.dp, color = Serelina.colors.text3)
    Text(title, Modifier.semantics { heading() }, textAlign = TextAlign.Center, style = Serelina.type.sheetTitle)
    Text(text, color = Serelina.colors.text2, textAlign = TextAlign.Center, style = Serelina.type.body)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(10.dp), content = buttons)
}

@Composable
internal fun AddChildButton(actions: NoChildActions) =
    PrimaryButton(stringResource(Res.string.nochild_add_child), actions.onAddChild, Modifier.fillMaxWidth())

/**
 * Les deux façons de remplir ce foyer. Après la perte du précédent, l'invitation d'abord : dès qu'un enfant est ajouté ici,
 * le serveur refuse de rejoindre un autre foyer (planche H5.16).
 */
@Composable
internal fun AddOrJoin(actions: NoChildActions) {
    val scan = stringResource(Res.string.nochild_scan)
    if (actions.onLostSeen == null) {
        AddChildButton(actions)
        SecondaryButton(scan, actions.onJoin, Modifier.fillMaxWidth())
    } else {
        PrimaryButton(scan, actions.onJoin, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(Res.string.nochild_add_child), actions.onAddChild, Modifier.fillMaxWidth())
    }
}

/** Les deux cartes côte à côte (planche H10.14), aux textes plus courts qu'au téléphone. */
@Composable
internal fun NoChildCards(actions: NoChildActions) = Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
    Card(Modifier.weight(1f, fill = false).widthIn(max = CardMaxWidth)) {
        Text(stringResource(Res.string.nochild_title), Modifier.semantics { heading() }, style = Serelina.type.sheetTitle)
        Text(stringResource(Res.string.nochild_ready), color = Serelina.colors.text2, style = Serelina.type.body)
        Column(Modifier.fillMaxWidth().padding(top = Space.m), Arrangement.spacedBy(Space.s)) {
            AddOrJoin(actions)
        }
    }
    HouseholdCard(
        stringResource(Res.string.nochild_invite_text_short),
        actions.onInvite,
        Modifier.weight(1f, fill = false).widthIn(max = CardMaxWidth),
        wide = true,
    )
}

/** « Le foyer » : toute la carte mène à l'invitation. [wide] : « Inviter » prend toute la ligne (H10.14). */
@Composable
internal fun HouseholdCard(text: String, onInvite: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) =
    Card(modifier.fillMaxWidth(), onInvite) {
        Text(stringResource(Res.string.nochild_household), color = Serelina.colors.text2, style = Serelina.type.label)
        Text(text, style = Serelina.type.body)
        val invite = stringResource(Res.string.nochild_invite)
        if (wide) {
            Row(Modifier.fillMaxWidth().padding(top = Space.m), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(invite, style = Serelina.type.body)
                Icon(Res.drawable.ic_chevron_right, label = null, size = Sizes.iconSmall, color = Serelina.colors.text3)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(invite, style = Serelina.type.button)
                Icon(Res.drawable.ic_chevron_right, label = null, size = Sizes.iconSmall)
            }
        }
    }
