package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.waiting
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Une réponse plus rapide ne montre rien : un rond qui apparaît et disparaît aussitôt ferait sursauter. */
private const val VISIBLE_AFTER_MILLIS = 400L

/** Le rond d'attente, de la couleur du contenu autour de lui. */
@Composable
internal fun Spinner(modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.waiting)
    CircularProgressIndicator(
        modifier.size(20.dp).semantics { contentDescription = label },
        color = LocalContentColor.current,
        strokeWidth = 2.dp,
    )
}

/** Remplace [content] par le rond d'attente quand [busy] dure, sans changer de taille. */
@Composable
internal fun Waiting(busy: Boolean, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (busy) delay(VISIBLE_AFTER_MILLIS)
        shown = busy
    }
    val hidden by animateFloatAsState(if (shown) 0f else 1f)
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.graphicsLayer { alpha = hidden }) { content() }
        if (shown) Spinner()
    }
}
