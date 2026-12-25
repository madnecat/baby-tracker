package fr.candelaresi.serelina.ui.growth.measure

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.growth.date
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.growth.valuesText
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.measure_remove_confirm
import fr.candelaresi.serelina.ui.resources.measure_remove_text
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/** « Supprimer la mesure ? » (planche H4.10). Elle se renote : pas de rouge. */
@Composable
internal fun RemoveMeasureSheet(id: String, session: GrowthSession, close: () -> Unit) {
    val answer by session.reader.growth.collectAsState()
    val growth = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    OwnsSending(session.removal)
    OnDone(session.removal) { close() }
    // Supprimée, d'ici ou par l'autre parent : la question reste à l'écran le temps que la feuille se ferme.
    val gone = growth.find(id) == null
    LaunchedEffect(gone) { if (gone) close() }
    val measurement = remember { growth.find(id) } ?: return
    Text(stringResource(Res.string.measure_remove_text, measureDay(measurement.date), valuesText(measurement)), style = Serelina.type.body)
    SaveButton(session.removal, { session.removal.remove(id) }, text = stringResource(Res.string.measure_remove_confirm))
    SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
