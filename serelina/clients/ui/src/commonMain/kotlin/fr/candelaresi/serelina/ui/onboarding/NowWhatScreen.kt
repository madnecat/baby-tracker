package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.ChoiceCard
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_baby
import fr.candelaresi.serelina.ui.resources.ic_circle_check
import fr.candelaresi.serelina.ui.resources.ic_qr_code
import fr.candelaresi.serelina.ui.resources.now_what_account_created
import fr.candelaresi.serelina.ui.resources.now_what_add_child
import fr.candelaresi.serelina.ui.resources.now_what_add_child_detail
import fr.candelaresi.serelina.ui.resources.now_what_intro
import fr.candelaresi.serelina.ui.resources.now_what_join
import fr.candelaresi.serelina.ui.resources.now_what_join_detail
import fr.candelaresi.serelina.ui.resources.now_what_later
import fr.candelaresi.serelina.ui.resources.now_what_title
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Et maintenant ? » (planche H7.3), juste après la création du compte. Rien n'y est obligatoire. */
@Composable
internal fun NowWhatScreen(onAddChild: () -> Unit, onJoin: () -> Unit, onLater: () -> Unit) = FlowScreen(
    stringResource(Res.string.now_what_title),
    footer = { TextAction(stringResource(Res.string.now_what_later), onLater) },
) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(Space.s),
        Alignment.CenterVertically,
    ) {
        Icon(Res.drawable.ic_circle_check, label = null, size = 22.dp)
        Text(stringResource(Res.string.now_what_account_created), style = Serelina.type.button)
    }
    FlowIntro(stringResource(Res.string.now_what_intro))
    ChoiceCard(
        Res.drawable.ic_baby,
        stringResource(Res.string.now_what_add_child),
        stringResource(Res.string.now_what_add_child_detail),
        onAddChild,
    )
    ChoiceCard(
        Res.drawable.ic_qr_code,
        stringResource(Res.string.now_what_join),
        stringResource(Res.string.now_what_join_detail),
        onJoin,
    )
}
