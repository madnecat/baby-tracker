package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.rememberLast
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bag_discard_confirm
import fr.candelaresi.serelina.ui.resources.bag_discard_text
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.dayText
import fr.candelaresi.serelina.ui.units.volumeText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** « Jeter la poche n°5 ? » (planche H5.23), en couleur normale : c'est un geste de tous les jours. */
@Composable
internal fun DiscardBagSheet(bagId: String, session: FreezerSession, close: () -> Unit) {
    val answer by session.reader.freezer.collectAsStateWithLifecycle()
    val freezer = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    val form = session.discard
    OwnsSending(form)
    OnDone(form) { close() }
    val found = freezer.bags.find { it.id == bagId }
    val bag = rememberLast(bagId, found)
    // Partie pendant que la question était ouverte : elle se ferme, comme après notre propre réponse.
    LaunchedEffect(found == null) { if (bag != null && found == null && !form.sending && form.problem == null) close() }
    // Partie juste avant notre envoi : le dire, plutôt que de proposer encore de la jeter.
    if (bag == null || found == null && form.problem != null) return BagGone(close)
    Text(
        stringResource(Res.string.bag_discard_text, volumeText(bag.quantityMl), dayText(LocalDate.parse(bag.frozenOn), LocalDate.parse(freezer.today))),
        style = Serelina.type.body,
    )
    StockProblemNote(form.problem)
    PrimaryButton(stringResource(Res.string.bag_discard_confirm), { form.discard(bagId) }, Modifier.fillMaxWidth(), busy = form.sending)
    SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
