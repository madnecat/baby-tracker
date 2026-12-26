package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.GiantButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.navigation.barInsets
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contraction_cancel
import fr.candelaresi.serelina.ui.resources.contraction_end
import fr.candelaresi.serelina.ui.resources.contraction_end_hint
import fr.candelaresi.serelina.ui.resources.contraction_last
import fr.candelaresi.serelina.ui.resources.contraction_start_hint
import fr.candelaresi.serelina.ui.resources.event_contraction
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.preciseDurationText
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.TodayButton
import fr.candelaresi.serelina.ui.today.isBusy
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Au-delà, un bouton plus large n'aide plus le pouce. */
private val PadWidth = 480.dp

/** Combien de temps après sa fin on demande l'intensité d'une contraction. */
private val AskFor = 10.minutes

/**
 * Le bas d'Aujourd'hui pour la personne enceinte (planches H8.1 à H8.3) : le très grand bouton, toujours au même endroit.
 * L'intensité se dit juste au-dessus de lui, sans rien ouvrir : la contraction est déjà enregistrée.
 */
@Composable
internal fun ContractionPad(today: TodayResponse, now: Instant, actions: TodayActions, contractions: Contractions) {
    val running = today.timers.orEmpty().find { it.kind == EventKind.Contraction }
    val last = today.contractionsLastHour?.last?.takeIf { running == null && it.endedAt != null }
    Box(Modifier.fillMaxWidth().windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom)).padding(top = Space.m), Alignment.Center) {
        Column(Modifier.widthIn(max = PadWidth).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Appearing(last?.takeIf { now - Instant.parse(it.endedAt!!) < AskFor }) {
                Column(Modifier.fillMaxWidth().padding(bottom = Space.m), Arrangement.spacedBy(Space.s)) {
                    IntensityChips(contractions.intensityOf(it)) { intensity -> contractions.choose(it.id, intensity) }
                }
            }
            GiantButton(
                stringResource(if (running == null) Res.string.event_contraction else Res.string.contraction_end),
                stringResource(if (running == null) Res.string.contraction_start_hint else Res.string.contraction_end_hint),
                { if (running == null) actions.startContraction() else actions.timer(running, TimerAction.Stop) },
                Modifier.fillMaxWidth(),
                busy = actions.busy == TodayButton.StartContraction || running != null && actions.isBusy(running, TimerAction.Stop),
            )
            // La même hauteur dans les deux cas : le bouton ne bouge pas.
            Box(Modifier.heightIn(min = Sizes.touch), Alignment.Center) {
                when {
                    running != null -> TextAction(stringResource(Res.string.contraction_cancel), { actions.cancel(running) }, enabled = actions.busy != TodayButton.Cancel(running.id))
                    last != null -> Text(lastText(last, contractions.intensityOf(last), now), color = Serelina.colors.text2, style = Serelina.type.body, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** « Dernière il y a 4 min · 1 min 03 · forte ». « Il y a » se compte depuis sa fin. */
@Composable
private fun lastText(last: ContractionResponse, intensity: Intensity?, now: Instant): String = listOfNotNull(
    stringResource(Res.string.contraction_last, agoText(Instant.parse(last.endedAt!!), now)),
    last.durationSeconds?.let { preciseDurationText(it.seconds) },
    intensity?.let { stringResource(it.label).lowercase() },
).joinToString(SEPARATOR)
