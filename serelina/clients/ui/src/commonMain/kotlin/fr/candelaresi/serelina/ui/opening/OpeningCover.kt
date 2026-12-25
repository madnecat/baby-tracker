package fr.candelaresi.serelina.ui.opening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.platform.ReopeningImage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.opening_updating
import fr.candelaresi.serelina.ui.theme.ThemeMode
import org.jetbrains.compose.resources.stringResource

private const val COVER_MILLIS = 180

/** La nuit, la fleur part plus doucement. */
internal fun uncoverMillis(night: Boolean) = if (night) 500 else 350

/** Le logo s'efface avant le fond : il ne se mélange pas aux textes de l'écran. */
private const val SYMBOL_SHARE = 0.6f

internal fun symbolExit(night: Boolean, reducedMotion: Boolean): ExitTransition {
    val leaving = uncoverMillis(night)
    val fade = fadeOut(tween((leaving * SYMBOL_SHARE).toInt()))
    return if (reducedMotion) fade else fade + scaleOut(tween(leaving), targetScale = 1.1f)
}

/**
 * La fleur du retour, sur le fond de l'écran qu'elle couvre : seul le contenu change, pas la lumière. [reducedMotion] :
 * relu à chaque retour, le réglage a pu changer pendant l'absence. [reopening] : la même, immobile, déjà à l'écran.
 */
@Composable
internal fun OpeningCover(opening: Opening, reopening: ReopeningImage?, reducedMotion: () -> Boolean) {
    val cover = opening.cover
    val still = remember(cover) { reducedMotion() }
    // En partant, elle garde ses couleurs.
    var theme by remember { mutableStateOf(ThemeMode.Light) }
    if (cover != null) theme = cover
    val night = theme == ThemeMode.Night
    val alreadyThere = reopening?.shown == true
    val enter = if (alreadyThere) EnterTransition.None else fadeIn(tween(COVER_MILLIS))
    AnimatedVisibility(cover != null, enter = enter, exit = fadeOut(tween(uncoverMillis(night)))) {
        Box(
            Modifier.fillMaxSize().background(theme.colors.page.background).then(if (cover != null) Modifier.skips(opening) else Modifier),
            Alignment.Center,
        ) {
            TurningSymbol(
                if (theme.colors.isDark) SymbolColors.OnDark else SymbolColors.OnLight,
                Turning.of(night, still),
                turning = cover != null && !alreadyThere,
                Modifier.animateEnterExit(EnterTransition.None, symbolExit(night, still))
                    .alpha(if (night) NIGHT_SYMBOL_ALPHA else 1f),
            )
        }
    }
}

/** Un appui n'importe où la passe. En partant, elle laisse passer les appuis : l'écran est déjà visible dessous. */
@Composable
private fun Modifier.skips(opening: Opening): Modifier {
    val updating = stringResource(Res.string.opening_updating)
    return pointerInput(opening) { detectTapGestures(onPress = { opening.skip() }) }.semantics {
        contentDescription = updating
        onClick {
            opening.skip()
            true
        }
    }
}
