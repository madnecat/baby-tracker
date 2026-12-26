package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.child.LocalChildSex
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.Fading
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.components.cardSurface
import fr.candelaresi.serelina.ui.contraction.Contractions
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.cards_edit
import fr.candelaresi.serelina.ui.resources.first_day_title
import fr.candelaresi.serelina.ui.resources.ic_arrow_down
import fr.candelaresi.serelina.ui.resources.ic_sliders_horizontal
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** La personne affichée, telle que l'écran en a besoin. [caregiver] : le nom de l'aidant, si c'est lui qui est connecté. */
@Immutable
internal class TodayPerson(
    val shown: ShownPerson,
    val adult: Boolean,
    val sex: ChildSex,
    val caregiver: String? = null,
    val severalChildren: Boolean = false,
    /** Les contractions qu'elle suit. `null` : elle ne les suit pas. */
    val contractions: Contractions? = null,
) {
    fun reader() = CardReader(shown.name, adult, caregiver != null, contractions != null)
}

/**
 * « Aujourd'hui » (planches H1.1 à H1.21, H9.2 à H9.4, H10.10) : les cartes dans l'ordre du serveur, ou l'écran de nuit.
 * Sans état ni appel : [state] vient de [TodayModel], ou de la page de démonstration. [night] : le thème Nuit est posé,
 * peut-être avant la première réponse. [banner] : l'annonce en cours, qui attend le matin pour s'afficher.
 */
@Composable
internal fun TodayScreen(
    person: TodayPerson,
    state: TodayState,
    actions: TodayActions,
    doors: TodayDoors,
    night: Boolean = state.night,
    banner: @Composable () -> Unit = {},
) = CompositionLocalProvider(LocalChildSex provides person.sex) {
    val now = currentMinute()
    val block = state.today?.night
    when {
        block != null -> NightScreen(person, state, block, now, actions, doors)
        night && state.today == null -> NightNotRead(person, state, actions)
        else -> DayScreen(person, state, now, actions, doors, banner)
    }
}

@Composable
private fun DayScreen(person: TodayPerson, state: TodayState, now: Instant, actions: TodayActions, doors: TodayDoors, banner: @Composable () -> Unit) =
    AppScreen(stringResource(Res.string.tab_today), overline = todayOverline(person.reader(), now)) {
        Column(Modifier.fillMaxSize()) {
            val cards: @Composable ColumnScope.() -> Unit = {
                if (person.caregiver != null) CaregiverTag(person.caregiver)
                banner()
                RefusedNote(state.refused ?: person.contractions?.refused)
                state.today?.let { StaleNote(Instant.parse(it.serverNow), state.problem, actions::retry) }
                Fading(state, key = { it.today != null }) { shown ->
                    if (shown.today == null) NothingYet(shown.problem, actions::retry) else DayCards(person, shown.today, now, actions, doors)
                }
            }
            if (person.contractions == null) ScrollingColumn(Modifier.weight(1f), cards)
            else WithContractionPad(state.today, now, actions, person.contractions, doors.onContractions, Modifier.weight(1f), cards)
            val firstDay = state.today?.let { TodayCard.FirstDay in TodayCard.shownIn(it) } ?: false
            if (LocalScreenContext.current.window == WindowClass.Compact && person.caregiver == null) {
                Appearing(Unit.takeIf { firstDay }) { ArrowToLog() }
            }
        }
    }

@Composable
private fun DayCards(person: TodayPerson, today: TodayResponse, now: Instant, actions: TodayActions, doors: TodayDoors) = Column(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(Space.m),
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // À côté du grand bouton, deux colonnes seraient trop étroites pour « Dernière heure ».
        val columns = if (person.contractions != null) 1 else columnsFor(maxWidth)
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

/** « Modifier les cartes », dans un bloc sous la dernière (planche H1.9). */
@Composable
private fun EditCardsButton(onClick: () -> Unit) = OnCard {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).cardSurface(Shapes.pill, onClick).padding(horizontal = Space.l, vertical = Space.s),
        Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(Res.drawable.ic_sliders_horizontal, label = null, size = 18.dp)
        Text(stringResource(Res.string.cards_edit), style = Serelina.type.button)
    }
}

/** « Tout commence avec le + », juste au-dessus de lui, tant que rien n'a jamais été noté (planche H7.7). */
@Composable
private fun ArrowToLog() = Column(Modifier.fillMaxWidth().padding(vertical = Space.s), Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally) {
    Text(stringResource(Res.string.first_day_title), style = Serelina.type.labelStrong)
    Icon(Res.drawable.ic_arrow_down, label = null, size = 20.dp)
}
