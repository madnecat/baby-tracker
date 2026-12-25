package fr.candelaresi.serelina.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_moon
import fr.candelaresi.serelina.ui.resources.suggestion_enable
import fr.candelaresi.serelina.ui.resources.suggestion_later
import fr.candelaresi.serelina.ui.resources.suggestion_night
import fr.candelaresi.serelina.ui.resources.trends_night_detail
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.spokenTime
import fr.candelaresi.serelina.ui.today.NIGHT_AND_NAPS
import io.ktor.client.call.body
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

/** La suggestion « Nuit et siestes », tant qu'elle n'a pas eu de réponse, ici ou dans Aujourd'hui. */
@Composable
internal fun SuggestionPlace(trends: Trends, session: TrendsSession) {
    RefusedNote(session.suggestion.problem)
    Appearing(trends.suggestion?.takeIf { it.key == NIGHT_AND_NAPS }) { NightAndNapsCard(it, nameOf(session.person), session.suggestion) }
}

/** « Voir nuit et siestes séparément ? », une seule fois (planche H4.3). */
@Composable
private fun NightAndNapsCard(suggestion: SuggestionCard, child: String, answer: SuggestionAnswer) = Card(Modifier.fillMaxWidth()) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Res.drawable.ic_moon, label = null, size = 22.dp)
        Text(stringResource(Res.string.suggestion_night, child), style = Serelina.type.body)
    }
    CardLabel(stringResource(Res.string.trends_night_detail, spokenTime(LocalTime.parse(suggestion.nightStart)), spokenTime(LocalTime.parse(suggestion.nightEnd))))
    EqualRow(Modifier.padding(top = 6.dp)) {
        SecondaryButton(stringResource(Res.string.suggestion_later), { answer.answer(false) }, size = ButtonSize.Card, busy = answer.answering == false)
        PrimaryButton(stringResource(Res.string.suggestion_enable), { answer.answer(true) }, size = ButtonSize.Card, busy = answer.answering == true)
    }
}
