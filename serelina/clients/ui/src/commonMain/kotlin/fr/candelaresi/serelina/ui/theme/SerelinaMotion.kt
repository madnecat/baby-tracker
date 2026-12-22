package fr.candelaresi.serelina.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme

/** La descente d'une feuille, et le fond assombri qui s'éclaircit avec elle. */
private const val SHEET_EXIT_MILLIS = 300

/**
 * Les mouvements de Material, sauf la fermeture d'une feuille : la sienne est si rapide qu'elle semble disparaître.
 * Material la règle par ces deux durées, dont aucun autre composant ne se sert chez nous.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal object SerelinaMotion : MotionScheme by MotionScheme.standard() {
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(SHEET_EXIT_MILLIS)

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(SHEET_EXIT_MILLIS)
}
