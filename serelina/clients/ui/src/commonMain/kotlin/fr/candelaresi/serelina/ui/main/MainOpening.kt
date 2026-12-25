package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import fr.candelaresi.serelina.ui.opening.AnswerFade
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.opening.ReturnToApp
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.mayBeNight
import fr.candelaresi.serelina.ui.today.TodayModel
import kotlinx.coroutines.flow.first

/** Au lancement, la marque attend la première réponse, ou son échec : l'écran d'attente ne se voit jamais. */
@Composable
internal fun OpeningWhileLoading(opening: Opening, today: TodayModel) = LaunchedEffect(opening, today) {
    if (!opening.starting) return@LaunchedEffect
    today.today.first { it.value != null || it.problem != null }
    awaitDrawn()
    opening.screenReady()
}

/**
 * Au retour dans l'app, relit Aujourd'hui : sous la fleur après une longue absence, en fondu sinon. [child] : un enfant
 * né, le seul à avoir des nuits. [busy] : une feuille est ouverte, une saisie commencée ne se cache pas.
 */
@Composable
internal fun OpeningOnReturn(opening: Opening, today: TodayModel, fade: AnswerFade, child: Boolean, mode: ThemeMode, busy: () -> Boolean) = ReturnToApp { absence ->
    // Rien encore à l'écran : c'est un premier chargement, qui continue.
    val old = today.today.value.value ?: return@ReturnToApp
    fade.expect()
    if (!opening.isLong(absence) || busy()) return@ReturnToApp today.refresh()
    val night = child && mayBeNight(today.clock.local(today.clock.now()).hour, wasNight = old.night != null)
    opening.coverWhile(if (night) ThemeMode.Night else mode) {
        today.refresh()
        awaitDrawn()
    }
}

/** Le temps que la réponse soit dessinée : sous la fleur, l'écran a fini de changer quand elle s'efface. */
private suspend fun awaitDrawn() = repeat(3) { withFrameNanos {} }
