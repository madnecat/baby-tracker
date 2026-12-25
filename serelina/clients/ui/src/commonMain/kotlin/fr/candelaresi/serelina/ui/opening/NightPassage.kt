package fr.candelaresi.serelina.ui.opening

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

// Une seconde en tout : le contenu s'efface, le fond change, le nouveau contenu apparaît. Jamais les deux mélangés.
private const val CONTENT_OUT_MILLIS = 400
private const val PAUSE_MILLIS = 150
private const val CONTENT_IN_MILLIS = 450
private const val GROUND_MILLIS = 700

/** Le passage du jour à la nuit, et retour. [night] : ce qu'on affiche, un peu en retard sur la réponse du serveur. */
@Stable
internal class NightPassage(night: Boolean) {
    var night by mutableStateOf(night)
        private set

    /** Le fond change déjà, pendant que l'ancien contenu s'efface. */
    var ground by mutableStateOf(night)
        private set
    private val opacity = Animatable(1f)
    val contentAlpha get() = opacity.value

    suspend fun to(night: Boolean) {
        ground = night
        if (night != this.night) {
            opacity.animateTo(0f, tween(CONTENT_OUT_MILLIS))
            this.night = night
            // Une animation plutôt qu'une attente : sans animations, Android la saute avec les autres.
            opacity.animateTo(0f, tween(PAUSE_MILLIS))
        }
        // Aussi quand le précédent passage a été interrompu.
        opacity.animateTo(1f, tween(CONTENT_IN_MILLIS))
    }

    suspend fun jumpTo(night: Boolean) {
        ground = night
        this.night = night
        opacity.snapTo(1f)
    }
}

/**
 * [night] : ce que dit le serveur pour [personId] ; changer de personne n'est pas un passage. [wait] : une feuille est ouverte, on ne change rien autour d'elle. [covered] : la
 * fleur cache l'écran, le changement n'a pas à se voir.
 */
@Composable
internal fun rememberNightPassage(personId: String, night: Boolean, wait: Boolean, covered: Boolean): NightPassage {
    val passage = remember(personId) { NightPassage(night) }
    LaunchedEffect(passage, night, wait, covered) {
        when {
            covered -> passage.jumpTo(night)
            // Un passage commencé finit : la feuille s'est ouverte pendant ce temps.
            wait && passage.contentAlpha == 1f -> Unit
            else -> passage.to(night)
        }
    }
    return passage
}

/** [content], qui s'efface puis revient pendant le passage, sur un fond qui va d'une couleur à l'autre. */
@Composable
internal fun NightPassageScreen(passage: NightPassage, ground: Color, content: @Composable () -> Unit) {
    val color by animateColorAsState(ground, tween(GROUND_MILLIS, delayMillis = PAUSE_MILLIS))
    Box(Modifier.fillMaxSize().background(color)) {
        Box(Modifier.graphicsLayer { alpha = passage.contentAlpha }) { content() }
    }
}
