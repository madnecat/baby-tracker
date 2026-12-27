package fr.candelaresi.serelina.ui.platform

import android.content.Context
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.ui.api.LIVE_PING_MILLIS
import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.lockscreen.TimerNotifications
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit

/**
 * L'app Android. OkHttp ne garde ni cookie ni réponse tant qu'on ne le lui demande pas.
 *
 * [testApiUrl] : l'API d'une version de test ; `null` dans l'app publiée.
 */
fun androidPlatform(context: Context, testApiUrl: String?, links: ReceivedLinks = ReceivedLinks()) = AppPlatform(
    apiBaseUrl = testApiUrl ?: PRODUCTION_API,
    testBuild = testApiUrl != null,
    clientName = ApiHeaders.CLIENT_ANDROID,
    // Le contexte de l'app, pas celui de la fenêtre : elle est recréée quand on déplie le téléphone.
    tokens = KeystoreTokenStore(context.applicationContext),
    settings = AndroidSettings(context.applicationContext),
    device = AndroidDevice(context.applicationContext),
    links = links,
    lockScreen = TimerNotifications(context.applicationContext),
    // Le délai du temps réel : OkHttp ignore celui que règle `ApiClient`.
    httpClient = { HttpClient(OkHttp) { engine { config { pingInterval(LIVE_PING_MILLIS, TimeUnit.MILLISECONDS) } } } },
)
