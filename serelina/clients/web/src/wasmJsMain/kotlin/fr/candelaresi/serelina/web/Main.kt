package fr.candelaresi.serelina.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import fr.candelaresi.serelina.ui.SerelinaApp
import fr.candelaresi.serelina.ui.platform.PRODUCTION_API
import fr.candelaresi.serelina.ui.platform.webPlatform
import kotlinx.browser.document
import kotlinx.browser.window

/** L'API de docker compose (serelina/README.md) : celle en ligne refuse les appels venus de localhost (CORS). */
private const val LOCAL_API = "http://localhost:8090"

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // Le lecteur d'écran prend la voix de la langue affichée : français ou, par défaut, anglais (composeResources).
    val language = if (window.navigator.language.startsWith("fr")) "fr" else "en"
    document.documentElement?.setAttribute("lang", language)
    val local = window.location.hostname == "localhost"
    val platform = webPlatform(if (local) LOCAL_API else PRODUCTION_API, testBuild = local)
    ComposeViewport(document.body!!) { SerelinaApp(platform) }
}
