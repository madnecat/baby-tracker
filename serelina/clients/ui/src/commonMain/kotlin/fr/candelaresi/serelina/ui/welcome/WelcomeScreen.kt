package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.contract.VersionResponse
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.app_name
import fr.candelaresi.serelina.ui.resources.server_checking
import fr.candelaresi.serelina.ui.resources.server_reachable
import fr.candelaresi.serelina.ui.resources.server_retry
import fr.candelaresi.serelina.ui.resources.server_unreachable
import fr.candelaresi.serelina.ui.resources.symbol_on_dark
import fr.candelaresi.serelina.ui.resources.welcome_tagline
import fr.candelaresi.serelina.ui.resources.wordmark_cream
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.brandGradient
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Le premier écran : la marque et la version du serveur, qui prouve que l'app parle à l'API (plan.md, J1).
 *
 * Inspiré de H7.1 (HF-Onboarding). Les boutons « Créer un compte » et « Se connecter » viennent avec C-204
 * (écrans de bienvenue et de compte), qui remplacera la ligne du serveur.
 *
 * [onLogoLongPress] : l'entrée de la page de démonstration, dans les versions de test seulement.
 */
@Composable
internal fun WelcomeScreen(loadServerVersion: suspend () -> ApiResult<VersionResponse>, onLogoLongPress: (() -> Unit)? = null) {
    // Un état observé par Compose : le changer redessine l'écran (comme `INotifyPropertyChanged`, sans l'écrire).
    var status by remember { mutableStateOf<ServerStatus>(ServerStatus.Checking) }
    var attempt by remember { mutableIntStateOf(0) }
    // Lancé à l'ouverture, puis à chaque changement de `attempt` ; annulé si l'écran se ferme.
    LaunchedEffect(attempt) {
        status = ServerStatus.Checking
        status = ServerStatus.of(loadServerVersion())
    }

    WelcomeContent(status, onRetry = { attempt++ }, onLogoLongPress)
}

@Composable
private fun WelcomeContent(status: ServerStatus, onRetry: () -> Unit, onLogoLongPress: (() -> Unit)?) {
    Column(
        // L'ordre compte : le dégradé couvre tout l'écran, puis le contenu évite l'encoche et les barres du système.
        modifier = Modifier
            .fillMaxSize()
            .background(brandGradient())
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painterResource(Res.drawable.symbol_on_dark),
            contentDescription = null,
            Modifier.size(132.dp).pointerInput(onLogoLongPress) {
                if (onLogoLongPress != null) detectTapGestures(onLongPress = { onLogoLongPress() })
            },
        )
        Spacer(Modifier.height(24.dp))
        Image(painterResource(Res.drawable.wordmark_cream), stringResource(Res.string.app_name), Modifier.height(16.dp))
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(Res.string.welcome_tagline),
            Modifier.widthIn(max = 280.dp),
            color = BrandColors.Cream,
            textAlign = TextAlign.Center,
            style = Serelina.type.body.copy(fontSize = 17.sp, lineHeight = 24.sp),
        )
        Spacer(Modifier.height(32.dp))
        ServerLine(status, onRetry)
    }
}

@Composable
private fun ServerLine(status: ServerStatus, onRetry: () -> Unit) {
    val text = when (status) {
        ServerStatus.Checking -> stringResource(Res.string.server_checking)
        is ServerStatus.Reachable -> stringResource(Res.string.server_reachable, status.version)
        ServerStatus.Unreachable -> stringResource(Res.string.server_unreachable)
    }
    Column(Modifier.heightIn(min = 72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text,
            // Le lecteur d'écran annonce le nouveau texte quand il change.
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = BrandColors.Cream,
            textAlign = TextAlign.Center,
            style = Serelina.type.label,
        )
        if (status == ServerStatus.Unreachable) {
            TextAction(stringResource(Res.string.server_retry), onRetry, color = BrandColors.Cream)
        }
    }
}
