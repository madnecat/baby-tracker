package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.volumeMl
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.log.BottleSheet
import fr.candelaresi.serelina.ui.log.DiaperSheet
import fr.candelaresi.serelina.ui.log.FeedSheet
import fr.candelaresi.serelina.ui.log.TemperatureSheet
import fr.candelaresi.serelina.ui.log.TimerBusy
import fr.candelaresi.serelina.ui.log.TimerSheet
import fr.candelaresi.serelina.ui.log.preventStarting
import fr.candelaresi.serelina.ui.resources.Res
import kotlin.time.Instant

/** Le contenu d'une saisie, avec les valeurs probables d'Aujourd'hui. [onTimers] : aller voir les minuteurs en cours. */
internal class EntryPanels(private val data: MainData, private val actions: MainActions, private val onTimers: (close: () -> Unit) -> Unit) {
    private val session get() = data.log
    private val person get() = session.person

    @Composable
    fun Content(kind: EventKind, close: () -> Unit) {
        val today = session.today.today ?: return NothingYet(session.today.problem, session.onRetryToday)
        val quick = today.quickEntry
        val entries = session.entries
        when (kind) {
            EventKind.Bottle -> {
                val last = today.lastTimes?.bottle ?: today.night?.lastFeed?.takeIf { it.kind == EventKind.Bottle }
                BottleSheet(quick.lastBottleMl, last?.takeIf { it.volumeMl == quick.lastBottleMl }, entries, close)
            }
            EventKind.Diaper -> DiaperSheet(entries, close)
            EventKind.Temperature -> {
                val last = today.fever?.takeIf { it.tenthsC == quick.lastTemperatureTenthsC }
                TemperatureSheet(quick.lastTemperatureTenthsC, last?.let { Instant.parse(it.measuredAt) }, entries, close)
            }
            EventKind.Medication -> Unit
            EventKind.Breastfeeding, EventKind.Sleep, EventKind.Outing, EventKind.TummyTime, EventKind.Contraction -> Timer(kind, today, close)
        }
    }

    @Composable
    private fun Timer(kind: EventKind, today: TodayResponse, close: () -> Unit) {
        // Jugé à l'ouverture, et de nouveau après un refus : le minuteur qu'on démarre ici ne doit pas se gêner lui-même.
        val refused = session.entries.problem.refusal == ErrorCode.TIMER_LIMIT_REACHED
        // Après un refus, Aujourd'hui se recharge : le minuteur qui gêne n'arrive qu'avec lui.
        val busy = remember(refused, today.timers.takeIf { refused }) { today.timers.orEmpty().preventStarting(kind) }
        if (busy) return TimerBusy(kind, nameOf(person), today.timers.orEmpty()) { onTimers(close) }
        // Démarré pour une autre personne : l'afficher, sinon rien ne dirait qu'il tourne.
        val started = {
            if (person.id != data.person.id) actions.onPerson(person)
            close()
        }
        if (kind == EventKind.Breastfeeding) FeedSheet(Side.of(today.quickEntry.suggestedSide), session.entries, started)
        else TimerSheet(kind, data.hasTabs, session.entries, started)
    }
}
