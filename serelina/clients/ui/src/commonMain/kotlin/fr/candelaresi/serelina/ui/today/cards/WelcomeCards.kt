package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.BirthCard
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.birth
import fr.candelaresi.serelina.ui.resources.birth_ask
import fr.candelaresi.serelina.ui.resources.birth_ask_detail
import fr.candelaresi.serelina.ui.resources.birth_due
import fr.candelaresi.serelina.ui.resources.first_day
import fr.candelaresi.serelina.ui.resources.first_day_text
import fr.candelaresi.serelina.ui.resources.first_day_title
import fr.candelaresi.serelina.ui.resources.first_day_title_caregiver
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.resources.ic_sparkles
import fr.candelaresi.serelina.ui.resources.suggestion
import fr.candelaresi.serelina.ui.resources.suggestion_enable
import fr.candelaresi.serelina.ui.resources.suggestion_later
import fr.candelaresi.serelina.ui.resources.suggestion_night
import fr.candelaresi.serelina.ui.resources.suggestion_night_detail
import fr.candelaresi.serelina.ui.resources.suggestion_once
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.spokenTime
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.TodayButton
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

// Les cartes qui disent quoi faire : le premier jour, la naissance, une fonction à activer.

/** « Tout commence avec le + » (planche H7.7). [caregiver] : pour un aidant, le + est le bouton « Noter ». */
@Composable
internal fun FirstDayCard(caregiver: Boolean, onLog: () -> Unit, modifier: Modifier = Modifier) = Card(modifier, onLog) {
    CardLabel(stringResource(Res.string.first_day))
    CardTitle(stringResource(if (caregiver) Res.string.first_day_title_caregiver else Res.string.first_day_title))
    CardHint(stringResource(Res.string.first_day_text))
}

/** « La naissance » d'un enfant à venir (planche H7.10) : toute la carte ouvre la feuille. Un aidant la voit sans pouvoir l'ouvrir. */
@Composable
internal fun BirthCard(birth: BirthCard, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    val due = birth.dueDate?.let { stringResource(Res.string.birth_due, dayAndMonth(LocalDate.parse(it))) }
    CardHeader(stringResource(Res.string.birth), end = due?.let { { CardLabel(it) } })
    if (onOpen == null) return@Card
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.birth_ask), style = Serelina.type.title)
        Icon(Res.drawable.ic_chevron_right, label = null, size = 18.dp)
    }
    CardLabel(stringResource(Res.string.birth_ask_detail))
}

/** « Nuit et siestes », proposée une seule fois (planche H1.6). */
@Composable
internal fun SuggestionCard(suggestion: SuggestionCard, child: String, actions: TodayActions, modifier: Modifier = Modifier) = Card(modifier) {
    CardHeader(stringResource(Res.string.suggestion), Res.drawable.ic_sparkles) { CardLabel(stringResource(Res.string.suggestion_once)) }
    Text(stringResource(Res.string.suggestion_night, child), style = Serelina.type.title)
    CardLabel(
        stringResource(
            Res.string.suggestion_night_detail,
            spokenTime(LocalTime.parse(suggestion.nightStart)),
            spokenTime(LocalTime.parse(suggestion.nightEnd)),
        ),
    )
    EqualRow(Modifier.padding(top = 6.dp)) {
        SecondaryButton(stringResource(Res.string.suggestion_later), { actions.answerSuggestion(false) }, size = ButtonSize.Card, busy = actions.busy == TodayButton.Suggestion(false))
        PrimaryButton(stringResource(Res.string.suggestion_enable), { actions.answerSuggestion(true) }, size = ButtonSize.Card, busy = actions.busy == TodayButton.Suggestion(true))
    }
}
