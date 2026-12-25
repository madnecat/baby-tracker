package fr.candelaresi.serelina.ui.growth

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.reference_boys
import fr.candelaresi.serelina.ui.resources.reference_girls
import fr.candelaresi.serelina.ui.resources.reference_later
import fr.candelaresi.serelina.ui.resources.reference_text
import fr.candelaresi.serelina.ui.theme.Serelina
import io.ktor.client.call.body
import org.jetbrains.compose.resources.stringResource

/** « Quelle référence ? » (planche H4.7). */
@Composable
internal fun ReferenceSheet(session: GrowthSession, close: () -> Unit) {
    val form = session.reference
    OwnsSending(form)
    OnDone(form) { close() }
    var chosen by remember { mutableStateOf<ChildSex?>(null) }
    fun choose(reference: ChildSex) {
        chosen = reference
        form.choose(reference)
    }
    Text(stringResource(Res.string.reference_text), style = Serelina.type.body)
    NotSavedNote(form.problem)
    EqualRow {
        SecondaryButton(stringResource(Res.string.reference_girls), { choose(ChildSex.Female) }, busy = form.sending && chosen == ChildSex.Female)
        SecondaryButton(stringResource(Res.string.reference_boys), { choose(ChildSex.Male) }, busy = form.sending && chosen == ChildSex.Male)
    }
    InfoNote(stringResource(Res.string.reference_later, nameOf(session.person)), icon = Res.drawable.ic_info)
}
