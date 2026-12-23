package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.NightModeResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.paused
import fr.candelaresi.serelina.ui.event.stopLabel
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.nochild.FullHeight
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.night_feed_side
import fr.candelaresi.serelina.ui.resources.timer_pause
import fr.candelaresi.serelina.ui.resources.timer_resume
import fr.candelaresi.serelina.ui.resources.timer_switch
import fr.candelaresi.serelina.ui.resources.today_night
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.spokenTimeWithMinutes
import fr.candelaresi.serelina.ui.today.cards.FirstDayCard
import fr.candelaresi.serelina.ui.today.cards.FreezerStockCard
import fr.candelaresi.serelina.ui.today.cards.SecondRunningTimer
import kotlin.time.Instant
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** Sur une grande fenêtre, la colonne reste étroite : l'essentiel de 3 h du matin tient au milieu du regard. */
private val NightWidth = 480.dp

/**
 * La nuit (planches H1.5, H1.15 à H1.17 et H1.21) : une colonne, et un gros bouton en bas. Le thème Nuit est posé par
 * les onglets, pour que tous passent en sombre ensemble.
 */
@Composable
internal fun NightScreen(person: TodayPerson, state: TodayState, night: NightModeResponse, now: Instant, actions: TodayActions, doors: TodayDoors) {
    val today = state.today ?: return
    val timers = today.timers.orEmpty().inTimerOrder()
    val phone = LocalScreenContext.current.window == WindowClass.Compact
    val overline = stringResource(Res.string.today_night, spokenTimeWithMinutes(LocalHouseholdClock.current.local(now).time, twoDigitHour = true))
    AppScreen(person.shown.name, overline) {
        FullHeight { visible ->
            Column(
                Modifier.widthIn(max = NightWidth).fillMaxWidth().heightIn(min = if (phone) visible.height else 0.dp),
                if (phone) Arrangement.SpaceBetween else Arrangement.spacedBy(Space.xl),
            ) {
                Column(Modifier.fillMaxWidth().padding(start = Space.xs, top = Space.l, end = Space.xs, bottom = Space.xl), Arrangement.spacedBy(Space.m)) {
                    if (person.caregiver != null) CaregiverTag(person.caregiver)
                    RefusedNote(state.refused)
                    if (state.problem != null) StaleNote(today, state.problem, actions::retry)
                    NightContent(person.shown.name, timers, night, now, actions)
                    today.freezer?.let { FreezerStockCard(it, doors.onFreezer, Modifier.fillMaxWidth()) }
                    if (TodayCard.FirstDay in TodayCard.shownIn(today)) FirstDayCard(person.caregiver != null, doors.onLog)
                }
                NightButtons(timers.firstOrNull(), night, actions, doors)
            }
        }
    }
}

/** Les blocs de la colonne, un filet entre deux. */
@Composable
private fun NightContent(name: String, timers: List<EventResponse>, night: NightModeResponse, now: Instant, actions: TodayActions) {
    val running = timers.firstOrNull()
    val feed = night.lastFeed
    if (running != null) {
        NightTimer(name, running, now)
    } else if (feed != null) {
        LastFeed(feed, now)
    }
    timers.drop(1).forEach {
        ListDivider()
        SecondRunningTimer(it, actions)
    }
    if (running?.kind == EventKind.Sleep && feed != null) {
        ListDivider()
        SmallLastFeed(feed, now)
    }
    val side = Side.of(night.suggestedSide)
    if (running == null && side != null && feed?.kind != EventKind.Bottle) {
        ListDivider()
        SuggestedSide(side)
    }
    night.tonight?.let { tonight ->
        if (running != null || feed != null) ListDivider()
        Tonight(tonight)
    }
}

/** Le gros bouton du bas. Sans minuteur, il suit le dernier repas : la tétée suggérée, ou le biberon. */
@Composable
private fun NightButtons(running: EventResponse?, night: NightModeResponse, actions: TodayActions, doors: TodayDoors) = Column(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(10.dp),
) {
    val side = Side.of(night.suggestedSide)
    when {
        running != null -> NightTimerButtons(running, actions)
        night.lastFeed?.kind == EventKind.Bottle ->
            NightButton(stringResource(EventKind.Bottle.label), doors.onBottle, EventKind.Bottle.icon)
        side != null ->
            NightButton(stringResource(Res.string.night_feed_side, stringResource(side.label)), { actions.startFeed(side) }, EventKind.Breastfeeding.icon)
    }
}

@Composable
private fun NightTimerButtons(event: EventResponse, actions: TodayActions) {
    val stop = { actions.timer(event, TimerAction.Stop) }
    if (event.paused) {
        NightButton(stringResource(Res.string.timer_resume), { actions.timer(event, TimerAction.Resume) })
        SecondaryButton(stopLabel(event), stop, Modifier.fillMaxWidth(), size = ButtonSize.Night)
        return
    }
    if (event.kind == EventKind.Breastfeeding) {
        EqualRow(gap = 10.dp) {
            SecondaryButton(stringResource(Res.string.timer_pause), { actions.timer(event, TimerAction.Pause) }, size = ButtonSize.Night)
            SecondaryButton(stringResource(Res.string.timer_switch), { actions.timer(event, TimerAction.SwitchSide) }, size = ButtonSize.Night)
        }
    }
    NightButton(stopLabel(event), stop)
}

@Composable
private fun NightButton(text: String, onClick: () -> Unit, icon: DrawableResource? = null) =
    PrimaryButton(text, onClick, Modifier.fillMaxWidth(), size = ButtonSize.Night, icon = icon)
