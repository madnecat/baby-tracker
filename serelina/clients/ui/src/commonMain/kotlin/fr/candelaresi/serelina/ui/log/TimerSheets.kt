package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.child.agreed
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.duration_minutes
import fr.candelaresi.serelina.ui.resources.feed_start
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.timer_asleep_ago
import fr.candelaresi.serelina.ui.resources.timer_asleep_ago_f
import fr.candelaresi.serelina.ui.resources.timer_asleep_ago_m
import fr.candelaresi.serelina.ui.resources.timer_asleep_now
import fr.candelaresi.serelina.ui.resources.timer_hint
import fr.candelaresi.serelina.ui.resources.timer_hint_caregiver
import fr.candelaresi.serelina.ui.resources.timer_same_running
import fr.candelaresi.serelina.ui.resources.timer_show
import fr.candelaresi.serelina.ui.resources.timer_show_both
import fr.candelaresi.serelina.ui.resources.timer_start_at
import fr.candelaresi.serelina.ui.resources.timer_start_detail
import fr.candelaresi.serelina.ui.resources.timer_start_now
import fr.candelaresi.serelina.ui.resources.timer_started_ago
import fr.candelaresi.serelina.ui.resources.timer_two_running
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.today.StartFeedTiles
import org.jetbrains.compose.resources.stringResource

/** « Tétée » : un appui sur un côté la démarre. [suggested] : `null`, aucun n'est mis en avant. */
@Composable
internal fun FeedSheet(suggested: Side?, entries: EntryForm, close: () -> Unit) {
    val id = rememberEntryId()
    var side by rememberSaveable { mutableStateOf<Side?>(null) }
    OwnsSending(entries)
    ClosesOnSaved(entries, id, close)

    Text(stringResource(Res.string.feed_start), color = Serelina.colors.text2, style = Serelina.type.body)
    StartFeedTiles(suggested, side.takeIf { entries.sending }) {
        side = it
        entries.save(EntryDraft.feed(id, it))
    }
    NotSavedNote(entries.problem)
}

/** « Il y a » : jusqu'à une demi-heure en un appui. */
private val StartedAgo = listOf(5, 10, 20, 30)

/**
 * « Sommeil » (planche H2.9), « Sortie » et « Temps sur le ventre » : un appui démarre le minuteur, maintenant ou plus
 * tôt. [hasJournal] : faux pour un aidant.
 */
@Composable
internal fun TimerSheet(kind: EventKind, hasJournal: Boolean, entries: EntryForm, close: () -> Unit) {
    val id = rememberEntryId()
    var moment by rememberOptionalMoment()
    OwnsSending(entries)
    ClosesOnSaved(entries, id, close)
    fun start(from: Moment) {
        if (entries.sending) return
        moment = from
        entries.save(EntryDraft(id, kind, from))
    }

    val sleep = kind == EventKind.Sleep
    PrimaryButton(
        stringResource(if (sleep) Res.string.timer_asleep_now else Res.string.timer_start_now),
        { start(Moment.Now) },
        Modifier.fillMaxWidth(),
        detail = stringResource(Res.string.timer_start_detail),
        busy = entries.sending && moment == Moment.Now,
    )
    MomentPicker(
        moment.takeUnless { it == Moment.Now },
        // « Autre… » ouvre la roue, qui demande à être confirmée ; une pastille démarre tout de suite.
        { if (it is Moment.At) moment = it else start(it) },
        if (sleep) agreed(Res.string.timer_asleep_ago_f, Res.string.timer_asleep_ago_m, Res.string.timer_asleep_ago) else stringResource(Res.string.timer_started_ago),
        StartedAgo,
    ) { stringResource(Res.string.duration_minutes, it) }
    val chosen = moment as? Moment.At
    Appearing(chosen) {
        PrimaryButton(stringResource(Res.string.timer_start_at, listTime(it.time)), { start(it) }, Modifier.fillMaxWidth(), busy = entries.sending && chosen != null)
    }
    NotSavedNote(entries.problem)
    Text(
        stringResource(if (hasJournal) Res.string.timer_hint else Res.string.timer_hint_caregiver),
        color = Serelina.colors.text2,
        style = Serelina.type.label,
    )
}

/** Deux minuteurs au plus par personne, jamais deux du même type : plutôt qu'un refus, le chemin vers celui qui tourne. */
@Composable
internal fun TimerBusy(kind: EventKind, name: String, timers: List<EventResponse>, onTimers: () -> Unit) {
    val same = timers.any { it.kind == kind }
    InfoNote(
        if (same) stringResource(Res.string.timer_same_running, stringResource(kind.label))
        else stringResource(Res.string.timer_two_running, name),
        icon = Res.drawable.ic_info,
    )
    PrimaryButton(stringResource(if (same) Res.string.timer_show else Res.string.timer_show_both), onTimers, Modifier.fillMaxWidth())
}

/** Vrai quand [kind] ne peut pas démarrer. */
internal fun List<EventResponse>.preventStarting(kind: EventKind) = size >= 2 || any { it.kind == kind }
