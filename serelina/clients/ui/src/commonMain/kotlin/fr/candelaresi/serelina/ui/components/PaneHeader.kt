package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import org.jetbrains.compose.resources.stringResource

/**
 * L'en-tête d'une feuille ou du panneau de droite : titre, personne concernée, croix.
 *
 * [ownerBelow] : la personne passe sous le titre. En grand texte, elle y passe toujours : à côté, elle le couperait.
 */
@Composable
internal fun PaneHeader(
    title: String,
    owner: Owner?,
    close: () -> Unit,
    margin: Dp,
    modifier: Modifier = Modifier,
    ownerBelow: Boolean = isLargeText,
) {
    Row(
        // La croix a une zone de 48 autour d'une icône de 24 : 12 de moins à droite l'alignent sur la marge.
        modifier.fillMaxWidth().padding(start = margin, end = margin - 12.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = if (ownerBelow) Alignment.Top else Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.s)) {
            // Une feuille en remplace une autre : son titre fond avec elle.
            Fading(title, key = { it }) {
                // 11 au-dessus et 11 dessous : le titre (26 de haut) reste en face de la croix.
                Text(it, Modifier.padding(vertical = 11.dp).semantics { heading() }, style = Serelina.type.sheetTitle)
            }
            if (ownerBelow) FadingOwner(owner)
        }
        if (!ownerBelow) FadingOwner(owner)
        IconAction(
            Res.drawable.ic_x,
            stringResource(Res.string.action_close),
            close,
            color = Serelina.colors.text2,
        )
    }
}

@Composable
private fun FadingOwner(owner: Owner?) = Fading(owner, key = { it }) { if (it != null) OwnerTag(it) }
