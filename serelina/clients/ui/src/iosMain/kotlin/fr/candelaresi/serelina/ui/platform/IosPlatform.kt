package fr.candelaresi.serelina.ui.platform

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.lockscreen.LockScreen
import fr.candelaresi.serelina.ui.lockscreen.NoLockScreen
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlin.experimental.ExperimentalNativeApi
import platform.Foundation.NSBundle

/** L'API de docker compose, vue du simulateur : il partage le réseau du Mac. */
private const val SIMULATOR_API = "http://localhost:8090"

/** L'app iPhone. En Debug, l'adresse de l'API vient du projet Xcode (`SERELINA_TEST_API_URL`, Serelina.xcconfig). */
@OptIn(ExperimentalNativeApi::class)
internal fun iosPlatform(lockScreen: LockScreen?, links: ReceivedLinks = ReceivedLinks()): AppPlatform {
    val testBuild = Platform.isDebugBinary
    return AppPlatform(
        apiBaseUrl = if (testBuild) testApi() else PRODUCTION_API,
        testBuild,
        clientName = ApiHeaders.CLIENT_IOS,
        tokens = KeychainTokenStore(),
        settings = IosSettings(),
        device = IosDevice(),
        links = links,
        lockScreen = lockScreen ?: NoLockScreen,
        httpClient = ::iosHttpClient,
    )
}

private fun testApi(): String =
    (NSBundle.mainBundle.objectForInfoDictionaryKey("SerelinaTestApiUrl") as? String)?.ifEmpty { null } ?: SIMULATOR_API

/** iOS garde d'office les cookies et des réponses sur le disque : ni l'un ni l'autre, ce sont des données de santé. */
private fun iosHttpClient() = HttpClient(Darwin) {
    engine {
        configureSession {
            HTTPCookieStorage = null
            URLCache = null
        }
    }
}
