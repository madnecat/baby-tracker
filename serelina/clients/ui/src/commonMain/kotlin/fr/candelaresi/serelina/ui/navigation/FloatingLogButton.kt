package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

private fun floatingMargin(window: WindowClass) = if (window == WindowClass.Compact) Space.xl else window.margin

/** La place qu'il prend en bas de l'écran, marge comprise. */
internal fun floatingLogSpace(window: WindowClass) = ButtonSize.Floating.minHeight + floatingMargin(window)

/** Le « + Noter » d'un aidant, qui n'a pas d'onglets : centré sur téléphone, à droite ailleurs (H1.11, H10.10). [night] : en Indigo. */
@Composable
internal fun FloatingLogButton(window: WindowClass, night: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
            .padding(floatingMargin(window)),
        contentAlignment = if (window == WindowClass.Compact) Alignment.BottomCenter else Alignment.BottomEnd,
    ) {
        val size = if (window == WindowClass.Compact) ButtonSize.FloatingPhone else ButtonSize.Floating
        val text = stringResource(Res.string.action_log)
        if (night) SecondaryButton(text, onClick, size = size, icon = Res.drawable.ic_plus)
        else PrimaryButton(text, onClick, size = size, icon = Res.drawable.ic_plus)
    }
}
