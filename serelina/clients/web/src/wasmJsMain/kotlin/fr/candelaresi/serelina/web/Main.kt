package fr.candelaresi.serelina.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import fr.candelaresi.serelina.ui.SerelinaApp
import fr.candelaresi.serelina.ui.api.PRODUCTION_API
import kotlinx.browser.document
import kotlinx.browser.window

/** L'API de docker compose (serelina/README.md) : celle en ligne refuse les appels venus de localhost (CORS). */
private const val LOCAL_API = "http://localhost:8090"

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val api = if (window.location.hostname == "localhost") LOCAL_API else PRODUCTION_API
    ComposeViewport(document.body!!) { SerelinaApp(api) }
}
