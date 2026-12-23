package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically

internal const val APPEAR_MILLIS = 220

/** Un message qui arrive dans une page, ou qui s'en va : la suite se déplace avec lui, rien ne saute. */
internal val Appear = expandVertically(tween(APPEAR_MILLIS)) + fadeIn(tween(APPEAR_MILLIS))
internal val Disappear = shrinkVertically(tween(APPEAR_MILLIS)) + fadeOut(tween(APPEAR_MILLIS))
