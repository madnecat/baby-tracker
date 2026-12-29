package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.snapFlingBehavior
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

// Le mouvement de la roue (essai de Thomas du 23 déc. : trop sec avec les réglages de Compose).

/** Lancée, elle ralentit longtemps, un peu plus vite qu'une liste d'iOS (qui vaut 0,48). */
private const val WHEEL_FRICTION = 0.6f

/**
 * Elle se pose sur la valeur la plus proche sans rebond, quatre fois plus doucement que Compose ne le fait d'office :
 * assez lentement pour ne pas repartir après avoir ralenti.
 */
private val Settling = spring(stiffness = 100f, visibilityThreshold = 0.5f)

@Composable
internal fun rememberWheelFling(list: LazyListState): TargetedFlingBehavior = remember(list) {
    snapFlingBehavior(SnapLayoutInfoProvider(list), exponentialDecay(WHEEL_FRICTION), Settling)
}

/** Où est le milieu de la roue, en lignes : 3,5 à mi-chemin entre la quatrième et la cinquième valeur. */
internal fun LazyListState.centeredPosition(): Float {
    val row = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return firstVisibleItemIndex.toFloat()
    return firstVisibleItemIndex + firstVisibleItemScrollOffset.toFloat() / row
}

/** Amène la valeur [index] au milieu. */
internal suspend fun LazyListState.settleOn(index: Int) {
    val row = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return
    animateScrollBy((index - centeredPosition()) * row, Settling)
}
