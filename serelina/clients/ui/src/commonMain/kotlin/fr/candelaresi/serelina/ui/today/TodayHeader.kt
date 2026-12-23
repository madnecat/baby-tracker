package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PersonTag
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.Waiting
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.stale_other
import fr.candelaresi.serelina.ui.resources.stale_unreachable
import fr.candelaresi.serelina.ui.resources.today_caregiver_tag
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.longDate
import fr.candelaresi.serelina.ui.time.spokenTimeWithMinutes
import fr.candelaresi.serelina.ui.today.cards.CardHint
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * La petite ligne au-dessus du titre : « Mardi 2 déc. · 14 h 05 ». Pour un parent, son nom d'abord ; pour un aidant, le
 * nom de l'enfant, sans l'heure (planches H1.1, H1.14 et H5.8).
 */
@Composable
internal fun todayOverline(reader: CardReader, now: Instant): String {
    val time = LocalHouseholdClock.current.local(now)
    val named = reader.adult || reader.caregiver
    val date = longDate(time.date, short = LocalScreenContext.current.window == WindowClass.Compact, inSentence = named)
    return listOfNotNull(reader.name.takeIf { named }, date, spokenTimeWithMinutes(time.time).takeUnless { reader.caregiver }).joinToString(SEPARATOR)
}

/** « Nounou · aidant » (planche H5.8) : qui est connecté, sur un téléphone qui passe parfois de main en main. */
@Composable
internal fun CaregiverTag(name: String) = PersonTag(name, text = stringResource(Res.string.today_caregiver_tag, name))

/** « Pas de connexion · à jour à 14:05 » : les cartes sont encore là, mais plus fraîches. */
@Composable
internal fun StaleNote(today: TodayResponse, problem: ApiProblem, onRetry: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth(),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically,
) {
    Text(
        stringResource(
            if (problem is ApiProblem.Unreachable) Res.string.stale_unreachable else Res.string.stale_other,
            listTime(Instant.parse(today.serverNow)),
        ),
        Modifier.weight(1f),
        color = Serelina.colors.text2,
        style = Serelina.type.label,
    )
    TextAction(stringResource(Res.string.flow_retry), onRetry)
}

/** Rien à montrer encore : le rond d'attente s'il tarde, ou l'échec et « Réessayer ». */
@Composable
internal fun NothingYet(problem: ApiProblem?, onRetry: () -> Unit) {
    if (problem == null) return Box(Modifier.fillMaxWidth().padding(top = Space.xxxl), Alignment.Center) { Waiting(busy = true) { Spacer(Modifier.size(20.dp)) } }
    Card(Modifier.fillMaxWidth()) {
        CardHint(problemText(problem))
        SecondaryButton(stringResource(Res.string.flow_retry), onRetry, size = ButtonSize.Card)
    }
}

/** Un bouton n'a rien pu changer : on le dit en tête, sans rien effacer. */
@Composable
internal fun RefusedNote(problem: ApiProblem?) {
    if (problem != null) InfoNote(problemText(problem), icon = Res.drawable.ic_info)
}
