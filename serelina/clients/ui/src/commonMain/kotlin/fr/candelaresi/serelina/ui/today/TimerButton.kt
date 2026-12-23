package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.actionLabel
import fr.candelaresi.serelina.ui.event.mainAction

/** Le bouton d'une action d'un minuteur, plein pour la principale ([primary]). Il montre qu'il attend jusqu'à ce que l'écran soit à jour. */
@Composable
internal fun TimerButton(event: EventResponse, action: TimerAction, actions: TodayActions, size: ButtonSize, modifier: Modifier = Modifier, primary: Boolean = action == event.mainAction) {
    val label = actionLabel(event, action)
    val onClick = { actions.timer(event, action) }
    if (primary) PrimaryButton(label, onClick, modifier, size, busy = actions.isBusy(event, action))
    else SecondaryButton(label, onClick, modifier, size, busy = actions.isBusy(event, action))
}
