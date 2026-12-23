package fr.candelaresi.serelina.ui.platform

import android.content.Context
import fr.candelaresi.serelina.contract.ApiHeaders
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/** L'app Android. OkHttp ne garde ni cookie ni réponse tant qu'on ne le lui demande pas. */
fun androidPlatform(context: Context, apiBaseUrl: String, testBuild: Boolean) = AppPlatform(
    apiBaseUrl,
    testBuild,
    clientName = ApiHeaders.CLIENT_ANDROID,
    // Le contexte de l'app, pas celui de la fenêtre : elle est recréée quand on déplie le téléphone.
    tokens = KeystoreTokenStore(context.applicationContext),
    httpClient = { HttpClient(OkHttp) },
)
