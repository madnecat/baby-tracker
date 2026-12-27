package fr.candelaresi.serelina.android

import android.content.Intent
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.candelaresi.serelina.ui.SerelinaApp
import fr.candelaresi.serelina.ui.SystemBars
import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.platform.androidPlatform

/** À partir de cette largeur du plus petit côté, Android parle de tablette. */
private const val TABLET_MIN_WIDTH_DP = 600

/** L'unique fenêtre de l'app Android. Tout ce qu'elle affiche est dans clients/ui. */
class MainActivity : ComponentActivity() {
    private val links = ReceivedLinks()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Un téléphone reste en portrait ; une tablette ou un pliant ouvert tourne librement. Plier ou déplier recrée
        // l'activité, et repasse donc ici.
        requestedOrientation =
            if (resources.configuration.smallestScreenWidthDp < TABLET_MIN_WIDTH_DP) SCREEN_ORIENTATION_PORTRAIT
            else SCREEN_ORIENTATION_UNSPECIFIED
        // Une fenêtre recréée, ou rouverte depuis les apps récentes, reçoit encore le lien qui l'avait ouverte.
        val reopened = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!reopened) receiveLink(intent)
        // Avant le premier affichage : les icônes de l'écran de bienvenue.
        drawUnderBars(SystemBars.Welcome)
        val platform = androidPlatform(this, BuildConfig.TEST_API_URL, links)
        setContent {
            SerelinaApp(platform, onSystemBars = ::drawUnderBars)
            AskForNotifications(this)
        }
    }

    /** Un lien d'e-mail ou d'invitation, l'app déjà ouverte. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveLink(intent)
    }

    private fun receiveLink(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) intent.dataString?.let(links::receive)
    }

    /** Dessine sous les barres du système, avec des icônes lisibles sur l'écran affiché. */
    private fun drawUnderBars(bars: SystemBars) = enableEdgeToEdge(
        statusBarStyle = barStyle(bars.lightTopIcons),
        navigationBarStyle = barStyle(bars.lightBottomIcons),
    )

    private fun barStyle(lightIcons: Boolean) =
        if (lightIcons) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
}
