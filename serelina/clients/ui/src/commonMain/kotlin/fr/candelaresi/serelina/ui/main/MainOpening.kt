package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import fr.candelaresi.serelina.ui.opening.AnswerFade
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.opening.ReturnToApp
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.KnownNight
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
 * Au retour dans l'app, relit Aujourd'hui : sous la fleur après une longue absence, en fondu sinon. [born] : un enfant
 * né, le seul à avoir des nuits. [writing] : une saisie est commencée.
 */
@Composable
internal fun OpeningOnReturn(
    opening: Opening,
    today: TodayModel,
    fade: AnswerFade,
    known: KnownNight,
    born: Boolean,
    mode: ThemeMode,
    writing: () -> Boolean,
) {
    fun theme(longAbsence: Boolean) = coverTheme(longAbsence, writing(), night = born && known.isNight(today.clock), mode)
    val themeOnReturn by rememberUpdatedState { theme(longAbsence = true).takeIf { today.today.value.value != null } }
    DisposableEffect(opening) {
        opening.themeOnReturn = { themeOnReturn() }
        onDispose { opening.themeOnReturn = { null } }
    }
    ReturnToApp { absence ->
        // Rien encore à l'écran : c'est un premier chargement, qui continue.
        if (today.today.value.value == null) return@ReturnToApp
        fade.expect()
        when (val theme = theme(opening.isLong(absence))) {
            null -> today.refresh()
            else -> opening.coverWhile(theme) {
                today.refresh()
                awaitDrawn()
            }
        }
    }
}

/** Les couleurs de la fleur. `null` : pas de fleur, un aller-retour ne se voit pas et une saisie commencée ne se cache pas. */
internal fun coverTheme(longAbsence: Boolean, writing: Boolean, night: Boolean, mode: ThemeMode): ThemeMode? = when {
    !longAbsence || writing -> null
    night -> ThemeMode.Night
    else -> mode
}

/** Le temps que la réponse soit dessinée : sous la fleur, l'écran a fini de changer quand elle s'efface. */
private suspend fun awaitDrawn() = repeat(3) { withFrameNanos {} }
