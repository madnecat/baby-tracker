package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Garde la roue et [selectedIndex] d'accord, dans les deux sens. À l'arrêt, c'est toujours [selectedIndex] qui gagne :
 * la roue ne montre jamais une autre valeur que celle qui sera enregistrée.
 */
@Composable
internal fun SyncSelection(list: LazyListState, selectedIndex: Int, onSelect: (Int) -> Unit, centered: () -> Int) {
    val haptics = LocalHapticFeedback.current
    // `rememberUpdatedState` : les boucles ci-dessous, lancées une fois, voient toujours la dernière valeur reçue.
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selectedIndex)
    // La valeur de départ du geste en cours et celles qu'il a données : l'écran peut les renvoyer avec du retard.
    // Toute autre valeur vient d'ailleurs, et l'emporte sur le geste.
    val sent = remember(list) { mutableSetOf<Int>() }

    LaunchedEffect(list) {
        snapshotFlow(centered).drop(1).collect { index ->
            if (sent.isEmpty()) sent += currentSelected
            if (index != currentSelected && currentSelected in sent) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                sent += index
                currentOnSelect(index)
            }
        }
    }
    // La valeur a changé ailleurs (une pastille « −10 min », le lecteur d'écran) : la roue s'arrête et la rejoint.
    LaunchedEffect(selectedIndex) {
        if (selectedIndex !in sent && centered() != selectedIndex) list.scrollToItem(selectedIndex)
    }
    // La roue s'arrête sur une valeur que l'écran n'a pas gardée (une heure future) : elle revient à la sienne.
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.filter { !it }.collect {
            // Le temps que l'écran réponde à la dernière valeur donnée.
            repeat(2) { withFrameNanos {} }
            if (!list.isScrollInProgress) {
                sent.clear()
                // D'un coup : en défilant, elle redonnerait à l'écran les valeurs qu'elle traverse.
                // `launch` : si le doigt reprend la roue, seul ce retour est annulé, pas la boucle.
                if (centered() != currentSelected) launch { list.scrollToItem(currentSelected) }
            }
        }
    }
}
