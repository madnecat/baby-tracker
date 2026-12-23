package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Spinner
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.invite_qr
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.BrandColors.Cream
import fr.candelaresi.serelina.ui.theme.BrandColors.Indigo
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import io.github.alexzhirkevich.qrose.options.QrBrush
import io.github.alexzhirkevich.qrose.options.solid
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import org.jetbrains.compose.resources.stringResource

private val CardSize = 200.dp
private val CodeSize = 168.dp

/**
 * La carte du QR code ; [url] : `null` tant qu'on l'attend.
 *
 * Exception aux rôles de couleur : Indigo sur Crème même en thème sombre, des appareils photo lisent mal un code
 * inversé.
 */
@Composable
internal fun InviteCode(url: String?, modifier: Modifier = Modifier) {
    val line = Serelina.colors.line
    Box(
        modifier.size(CardSize).clip(Shapes.card).background(BrandColors.Cream).border(Sizes.hairline, line, Shapes.card),
        Alignment.Center,
    ) {
        Crossfade(url) { shown ->
            if (shown == null) {
                CompositionLocalProvider(LocalContentColor provides BrandColors.Indigo) { Spinner() }
            } else {
                val painter = rememberQrCodePainter(shown) { colors { dark = QrBrush.solid(BrandColors.Indigo) } }
                Image(painter, stringResource(Res.string.invite_qr), Modifier.size(CodeSize))
            }
        }
    }
}
