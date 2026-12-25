package fr.candelaresi.serelina.ui.opening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import fr.candelaresi.serelina.ui.theme.ThemeMode

private const val COVER_MILLIS = 180

/** La nuit, la fleur part plus doucement. */
internal fun uncoverMillis(night: Boolean) = if (night) 500 else 350

/** Le logo s'efface avant le fond : il ne se mélange pas aux textes de l'écran. */
private const val SYMBOL_SHARE = 0.6f

/** La nuit, le logo éclaire moins. */
internal const val NIGHT_SYMBOL_ALPHA = 0.7f

/** La fleur du retour, sur le fond de l'écran qu'elle couvre : seul le contenu change, pas la lumière. */
@Composable
internal fun OpeningCover(opening: Opening, reducedMotion: Boolean) {
    val cover = opening.cover
    // En partant, elle garde ses couleurs.
    var theme by remember { mutableStateOf(ThemeMode.Light) }
    if (cover != null) theme = cover
    val night = theme == ThemeMode.Night
    val leaving = uncoverMillis(night)
    AnimatedVisibility(cover != null, enter = fadeIn(tween(COVER_MILLIS)), exit = fadeOut(tween(leaving))) {
        Box(
            Modifier.fillMaxSize().background(theme.colors.page.background).pointerInput(opening) { detectTapGestures(onPress = { opening.skip() }) },
            Alignment.Center,
        ) {
            val grow = if (reducedMotion) null else scaleOut(tween(leaving), targetScale = 1.1f)
            val fade = fadeOut(tween((leaving * SYMBOL_SHARE).toInt()))
            TurningSymbol(
                if (theme.colors.isDark) SymbolColors.OnDark else SymbolColors.OnLight,
                turningFor(night, reducedMotion),
                turning = cover != null,
                Modifier.animateEnterExit(EnterTransition.None, if (grow == null) fade else fade + grow)
                    .alpha(if (night) NIGHT_SYMBOL_ALPHA else 1f),
            )
        }
    }
}

internal fun turningFor(night: Boolean, reducedMotion: Boolean) = when {
    reducedMotion -> Turning.Still
    night -> Turning.Night
    else -> Turning.Day
}
