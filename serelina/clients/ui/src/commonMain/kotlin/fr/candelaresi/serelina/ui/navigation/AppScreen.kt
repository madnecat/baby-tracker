package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.components.pressArea
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_left
import fr.candelaresi.serelina.ui.resources.people_settings
import fr.candelaresi.serelina.ui.resources.person_switch
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/**
 * Ce que la coquille donne aux écrans. [person] : `null` quand elle est déjà dans la barre latérale. [bottomSpace] : la
 * place d'un bouton flottant, à laisser vide sous le contenu.
 */
internal class ScreenContext(
    val window: WindowClass,
    val bottomSpace: Dp,
    val person: ShownPerson?,
    val onPerson: () -> Unit,
    val timers: @Composable () -> Unit,
)

internal val LocalScreenContext = compositionLocalOf<ScreenContext> { error("MainShell manque autour de cet écran") }

/** Le retour en haut d'un écran : « ‹ Réglages ». [to] : le titre de l'écran où il mène. */
internal class BackLink(val to: String, val onClick: () -> Unit)

/** Le retour d'un détail, vers la liste d'où il vient : l'onglet, ou les Réglages. */
@Composable
internal fun Navigator.backToList(from: Screen): BackLink {
    // Pendant que l'écran s'en va, on est déjà ailleurs.
    val list = remember { if (inSettings) Res.string.people_settings else tab.label }
    return BackLink(stringResource(list)) { back(from) }
}

/**
 * Le gabarit d'un écran : son titre en haut, qui ne bouge pas, et [content] dessous, avec les marges de la largeur
 * affichée. [content] défile lui-même, par exemple avec [ScrollingColumn].
 *
 * [overline] : la petite ligne au-dessus du titre, comme la date. [back] : absent sur le premier écran d'un onglet, qui
 * montre l'avatar à la place.
 *
 * Affiché à côté de sa liste, un détail n'a que son contenu.
 */
@Composable
internal fun AppScreen(
    title: String,
    overline: String? = null,
    back: BackLink? = null,
    content: @Composable () -> Unit,
) {
    if (LocalInSidePane.current) return content()
    val context = LocalScreenContext.current
    // Au moins 32 en haut sur une grande fenêtre ; sur téléphone, l'encoche puis 10.
    val top = barInsets.only(WindowInsetsSides.Top).add(WindowInsets(top = 10.dp))
        .let { if (context.window == WindowClass.Compact) it else it.union(WindowInsets(top = Space.xxl)) }
    // Un fond opaque : pendant le retour en glissant, l'écran précédent est juste derrière.
    Column(Modifier.fillMaxSize().background(Serelina.surface.background).windowInsetsPadding(top)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = context.window.margin).padding(bottom = if (context.window == WindowClass.Compact) Space.m else Space.l),
            Arrangement.spacedBy(Space.l),
        ) {
            ScreenHeader(title, overline, back, context)
            context.timers()
        }
        Box(Modifier.weight(1f).padding(horizontal = context.window.margin)) { content() }
    }
}

@Composable
private fun ScreenHeader(title: String, overline: String?, back: BackLink?, context: ScreenContext) {
    Row(verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            if (back != null) {
                BackLine(back)
                if (overline != null) Overline(overline)
            } else {
                // Toujours une ligne, même vide : d'un onglet à l'autre, ni le titre ni l'avatar ne bougent.
                Overline(overline.orEmpty(), maxLines = 1)
            }
            Text(title, Modifier.semantics { heading() }, style = Serelina.type.screenTitle)
        }
        if (back == null && context.person != null) AvatarButton(context.person, context.onPerson)
    }
}

@Composable
private fun Overline(text: String, maxLines: Int = Int.MAX_VALUE) = Text(
    text,
    // Vide, le lecteur d'écran ne s'y arrête pas.
    if (text.isEmpty()) Modifier.clearAndSetSemantics {} else Modifier,
    color = Serelina.colors.text2,
    overflow = TextOverflow.Ellipsis,
    maxLines = maxLines,
    style = Serelina.type.label,
)

/** La place de la ligne de retour, pour garder le titre près du haut (planche H6.1). Le doigt, lui, a toujours 48. */
private val BackLineHeight = 28.dp

/** N'occupe que [height] dans la page, et déborde d'autant au-dessus et au-dessous. */
internal fun Modifier.overflowVertically(height: Dp) = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    val taken = height.roundToPx()
    layout(content.width, taken) { content.place(0, (taken - content.height) / 2) }
}

/** Le voile de la ligne de retour : plus bas que la zone à toucher, sinon il collerait au titre. */
private val BackVeilHeight = 32.dp

/** « ‹ Réglages » : la ligne de retour, au-dessus du titre. */
@Composable
internal fun BackLine(back: BackLink) {
    val touches = remember { MutableInteractionSource() }
    Row(
        Modifier.overflowVertically(BackLineHeight).heightIn(min = Sizes.touch)
            // Le chevron a un vide à sa gauche dans son icône : décalé, il s'aligne sur le titre.
            .offset(x = (-7).dp)
            .pressArea(
                Modifier.clickable(touches, indication = null, role = Role.Button, onClick = back.onClick)
                    .wrapContentHeight()
                    .clip(Shapes.field)
                    .indication(touches, LocalIndication.current)
                    .heightIn(min = BackVeilHeight),
            ),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Res.drawable.ic_chevron_left, label = null)
        // 17, la taille du retour sur iPhone : les 15 de la planche H6.1 paraissaient petits au doigt.
        Text(back.to, style = Serelina.type.title.copy(fontWeight = FontWeight.Normal))
    }
}

/** L'avatar en haut à droite : changer de personne, ouvrir les Réglages. Une cible de 48 autour d'un rond de 34. */
@Composable
private fun AvatarButton(person: ShownPerson, onClick: () -> Unit) {
    val label = stringResource(Res.string.person_switch, person.name)
    Box(
        Modifier.offset(x = 7.dp, y = 3.dp).size(Sizes.touch).clip(Shapes.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Avatar(person, size = AvatarSize.Header) }
}

/** Le contenu d'un écran, ou d'une de ses moitiés, qui défile jusque sous les barres du système. */
@Composable
internal fun ScrollingColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
        .padding(bottom = Space.xl + LocalScreenContext.current.bottomSpace),
    Arrangement.spacedBy(Space.m),
    content = content,
)
