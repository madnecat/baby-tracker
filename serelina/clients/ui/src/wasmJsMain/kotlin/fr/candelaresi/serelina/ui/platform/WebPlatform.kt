package fr.candelaresi.serelina.ui.platform

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import kotlin.js.ExperimentalWasmJsInterop

/** L'app web. Le navigateur range et renvoie lui-même le cookie de session, si on le lui demande à chaque appel. */
@OptIn(ExperimentalWasmJsInterop::class)
fun webPlatform(apiBaseUrl: String, testBuild: Boolean) = AppPlatform(
    apiBaseUrl,
    testBuild,
    clientName = null,
    tokens = NoTokenStore,
    settings = WebSettings,
    device = WebDevice,
    openedLink = openedAddress(),
    httpClient = { HttpClient(Js) { engine { configureRequest { credentials = "include".toJsString() } } } },
)
