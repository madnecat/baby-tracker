package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip

/**
 * Montre [content] tant que [value] n'est pas `null`. Il s'ouvre et se referme en poussant la suite en douceur ; en
 * partant, il garde sa dernière valeur.
 */
@Composable
internal fun <T : Any> Appearing(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    AnimatedVisibility(
        value != null,
        modifier,
        enter = Appear,
        exit = Disappear,
    ) { last?.let { content(it) } }
}

/** Fond l'ancien contenu dans le nouveau quand [key] change. Une autre valeur sous la même clé s'affiche sans transition.
 * [alignment] : ce qui reste en place quand la taille change. */
@Composable
internal fun <T> Fading(
    value: T,
    key: (T) -> Any?,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopStart,
    content: @Composable (T) -> Unit,
) = AnimatedContent(
    value,
    modifier,
    transitionSpec = { fadeIn(tween(APPEAR_MILLIS)) togetherWith fadeOut(tween(APPEAR_MILLIS)) using SizeTransform(clip = false) },
    contentAlignment = alignment,
    contentKey = key,
) { content(it) }
