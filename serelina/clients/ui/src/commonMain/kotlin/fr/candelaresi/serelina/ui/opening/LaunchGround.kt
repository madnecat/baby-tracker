package fr.candelaresi.serelina.ui.opening

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import fr.candelaresi.serelina.ui.theme.BrandColors

private const val LAUNCH_MILLIS = 250

/** L'Indigo uni que le téléphone affiche pendant le lancement (`FondLancement`, `themes.xml`), qui laisse place à la marque. */
@Composable
internal fun LaunchGround() {
    val opacity = remember { Animatable(1f) }
    LaunchedEffect(Unit) { opacity.animateTo(0f, tween(LAUNCH_MILLIS)) }
    Spacer(Modifier.fillMaxSize().drawBehind { drawRect(BrandColors.Indigo, alpha = opacity.value) })
}
