package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.onboarding.ChildSex
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.cards_edit
import fr.candelaresi.serelina.ui.resources.ic_sliders_horizontal
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.today.cards.LocalChildSex
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** La personne affichée, telle que l'écran en a besoin. [caregiver] : le nom de l'aidant, si c'est lui qui est connecté. */
@Immutable
internal class TodayPerson(val shown: ShownPerson, val adult: Boolean, val sex: ChildSex, val caregiver: String? = null) {
    fun reader() = CardReader(shown.name, adult, caregiver != null)
}

/**
 * « Aujourd'hui » (planches H1.1 à H1.21, H9.2 à H9.4, H10.10) : les cartes dans l'ordre du serveur, ou l'écran de nuit.
 * Sans état ni appel : [state] vient de [TodayModel], ou de la page de démonstration. [banner] : l'annonce
 * en cours, qui attend le matin pour s'afficher.
 */
@Composable
internal fun TodayScreen(person: TodayPerson, state: TodayState, actions: TodayActions, doors: TodayDoors, banner: @Composable () -> Unit = {}) =
    CompositionLocalProvider(LocalChildSex provides person.sex) {
        val now = currentMinute()
        val night = state.today?.night
        if (night != null) {
            NightScreen(person, state, night, now, actions, doors)
        } else {
            AppScreen(stringResource(Res.string.tab_today), overline = todayOverline(person.reader(), now)) {
                ScrollingColumn {
                    if (person.caregiver != null) CaregiverTag(person.caregiver)
                    banner()
                    DayContent(person, state, now, actions, doors)
                }
            }
        }
    }

@Composable
private fun DayContent(person: TodayPerson, state: TodayState, now: Instant, actions: TodayActions, doors: TodayDoors) {
    RefusedNote(state.refused)
    val today = state.today ?: return NothingYet(state.problem, actions::retry)
    if (state.problem != null) StaleNote(today, state.problem, actions::retry)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = columnsFor(maxWidth)
        CardGrid(rememberShownCards(today), columns, stripInColumn = person.caregiver != null) {
            TodayCardContent(it, person.reader(), now, actions, doors)
        }
    }
    if (doors.onEditCards != null) EditCardsButton(doors.onEditCards)
}

/** Les cartes affichées, avec celles qui se referment. */
@Composable
private fun rememberShownCards(today: TodayResponse): List<ShownCard> {
    val history = remember(today.personId) { CardHistory() }
    return remember(history, today) { history.update(today) }
}

/** Pas un état observé : il ne change qu'avec une nouvelle réponse, qui recompose déjà l'écran. */
private class CardHistory {
    private var cards = emptyList<ShownCard>()

    fun update(today: TodayResponse): List<ShownCard> = cards.updatedWith(today).also { cards = it }
}

/** « Modifier les cartes », sous la dernière (planche H1.1). */
@Composable
private fun EditCardsButton(onClick: () -> Unit) = Box(Modifier.fillMaxWidth(), Alignment.Center) {
    TextAction(stringResource(Res.string.cards_edit), onClick, icon = Res.drawable.ic_sliders_horizontal)
}
