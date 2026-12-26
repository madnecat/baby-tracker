package fr.candelaresi.serelina.ui.nochild

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.IconAction
import fr.candelaresi.serelina.ui.navigation.overflowVertically
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.household_lost_hint
import fr.candelaresi.serelina.ui.resources.household_lost_text
import fr.candelaresi.serelina.ui.resources.household_lost_title
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/** Pourquoi l'écran est vide : l'accès au foyer d'avant a pris fin (planche H5.16), sans dire qui l'a retiré. [onSeen] : `null`, rien à expliquer. */
@Composable
internal fun LostHouseholdCard(onSeen: (() -> Unit)?, modifier: Modifier = Modifier) = Appearing(onSeen) { seen ->
    Card(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.household_lost_title), Modifier.weight(1f).semantics { heading() }, style = Serelina.type.title)
            // La croix a 48 sous le doigt autour de 24 : elle s'aligne sur le bord et sur le titre sans grandir la carte.
            IconAction(Res.drawable.ic_x, stringResource(Res.string.action_close), seen, Modifier.offset(x = 12.dp).overflowVertically(24.dp), color = Serelina.colors.text2)
        }
        Text(stringResource(Res.string.household_lost_text), style = Serelina.type.body)
        Text(stringResource(Res.string.household_lost_hint), color = Serelina.colors.text2, style = Serelina.type.label)
    }
}
