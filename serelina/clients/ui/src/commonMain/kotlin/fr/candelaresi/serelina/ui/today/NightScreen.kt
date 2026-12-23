package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.NightModeResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.Fading
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.mainAction
import fr.candelaresi.serelina.ui.event.paused
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timerActions
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.nochild.FullHeight
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.freezer
import fr.candelaresi.serelina.ui.resources.night_start_feed
import fr.candelaresi.serelina.ui.resources.today_night
import fr.candelaresi.serelina.ui.theme.BrandColors.Night
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.today.cards.FirstDayCard
import fr.candelaresi.serelina.ui.today.cards.FreezerStockCard
import fr.candelaresi.serelina.ui.today.cards.SecondRunningTimer
import io.ktor.client.call.body
import kotlin.time.Instant
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/** Sur une grande fenêtre, la colonne reste étroite : l'essentiel de 3 h du matin tient au milieu du regard. */
private val NightWidth = 480.dp

/**
 * La nuit (planches H1.5, H1.15 à H1.17 et H1.21) : une colonne, et de gros boutons en bas. Le thème Nuit est posé par
 * les onglets, pour que tous passent en sombre ensemble.
 */
@Composable
internal fun NightScreen(person: TodayPerson, state: TodayState, night: NightModeResponse, now: Instant, actions: TodayActions, doors: TodayDoors) {
    val today = state.today ?: return
    val phone = LocalScreenContext.current.window == WindowClass.Compact
    AppScreen(stringResource(Res.string.today_night), nightOverline(person)) {
        FullHeight { visible ->
            Column(
                Modifier.widthIn(max = NightWidth).fillMaxWidth().heightIn(min = if (phone) visible.height else 0.dp),
                if (phone) Arrangement.SpaceBetween else Arrangement.spacedBy(Space.xl),
            ) {
                Column(Modifier.fillMaxWidth().padding(start = Space.xs, top = Space.l, end = Space.xs, bottom = Space.xl), Arrangement.spacedBy(Space.m)) {
                    if (person.caregiver != null) CaregiverTag(person.caregiver)
                    RefusedNote(state.refused)
                    StaleNote(Instant.parse(today.serverNow), state.problem, actions::retry)
                    // Un minuteur démarre ou s'arrête : tout le contenu change, en fondu.
                    Fading(NightMoment(today, night), key = NightMoment::timerIds) { NightContent(person.shown.name, it, now, actions) }
                    today.freezer?.let { FreezerStockCard(it, doors.onFreezer, Modifier.fillMaxWidth()) }
                    if (TodayCard.FirstDay in TodayCard.shownIn(today)) FirstDayCard(person.caregiver != null, doors.onLog)
                }
                Fading(NightMoment(today, night), key = { it.timerIds to it.running?.paused }, alignment = Alignment.BottomStart) { NightButtons(it, actions, doors) }
            }
        }
    }
}

/** L'avatar dit déjà qui c'est. Le prénom ne s'ajoute que s'il y a plusieurs enfants, pour ne pas noter chez le mauvais. */
private fun nightOverline(person: TodayPerson) = person.shown.name.takeIf { person.severalChildren }

/** La nuit, d'après l'heure de l'appareil, avant toute réponse : ni titre du jour ni annonce, qui repartiraient aussitôt. */
@Composable
internal fun NightNotRead(person: TodayPerson, state: TodayState, actions: TodayActions) = AppScreen(stringResource(Res.string.today_night), nightOverline(person)) {
    ScrollingColumn { NothingYet(state.problem, actions::retry) }
}

/** Ce que montre l'écran de nuit d'une réponse. */
@Immutable
private class NightMoment(today: TodayResponse, val night: NightModeResponse) {
    val timers = today.timers.orEmpty().inTimerOrder()
    val timerIds = timers.map { it.id }
    val running get() = timers.firstOrNull()
}

/** Les blocs de la colonne, un filet entre deux. */
@Composable
private fun NightContent(name: String, moment: NightMoment, now: Instant, actions: TodayActions) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m)) {
    val running = moment.running
    val night = moment.night
    val feed = night.lastFeed
    if (running != null) {
        NightTimer(name, running, now)
    } else if (feed != null) {
        LastFeed(feed, now)
    }
    moment.timers.drop(1).forEach {
        ListDivider()
        SecondRunningTimer(it, actions)
    }
    if (running?.kind == EventKind.Sleep && feed != null) {
        ListDivider()
        SmallLastFeed(feed, now)
    }
    night.tonight?.let { tonight ->
        if (running != null || feed != null) ListDivider()
        Tonight(tonight)
    }
}

/** Les gros boutons du bas. Sans minuteur, ils suivent le dernier repas : une tétée, d'un côté ou de l'autre, ou le biberon. */
@Composable
private fun NightButtons(moment: NightMoment, actions: TodayActions, doors: TodayDoors) = Column(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(10.dp),
) {
    val side = Side.of(moment.night.suggestedSide)
    val running = moment.running
    when {
        running != null -> NightTimerButtons(running, actions)
        moment.night.lastFeed?.kind == EventKind.Bottle ->
            PrimaryButton(stringResource(EventKind.Bottle.label), doors.onBottle, Modifier.fillMaxWidth(), size = ButtonSize.Night, icon = EventKind.Bottle.icon)
        side != null || moment.night.lastFeed != null -> {
            // La place de « Pause » et « Arrêter », qui arrivent ici : les tuiles ne bougent pas,
            // et un double appui n'arrête rien.
            Box(Modifier.heightIn(min = ButtonSize.Night.minHeight).padding(horizontal = Space.xs), Alignment.BottomStart) {
                Text(stringResource(Res.string.night_start_feed), color = Serelina.colors.text2, style = Serelina.type.body)
            }
            StartFeedTiles(side, (actions.busy as? TodayButton.StartFeed)?.side, actions::startFeed)
        }
    }
}

/**
 * Les côtés d'une tétée restent là où on vient de la démarrer : « Arrêter » à cette place, un double appui la
 * couperait. Un seul bouton plein : le côté en cours, « Reprendre » pendant une pause, sinon l'action principale.
 */
@Composable
private fun NightTimerButtons(event: EventResponse, actions: TodayActions) {
    val feeding = event.kind == EventKind.Breastfeeding
    EqualRow(Modifier.fillMaxWidth(), gap = 10.dp) {
        event.timerActions.forEach {
            TimerButton(event, it, actions, ButtonSize.Night, primary = it == event.mainAction && (event.paused || !feeding))
        }
    }
    if (feeding) FeedSideTiles(event, actions)
}
