package fr.candelaresi.serelina.ui.platform

import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.lockscreen.LockScreen
import fr.candelaresi.serelina.ui.lockscreen.NoLockScreen
import fr.candelaresi.serelina.ui.theme.Serelina
import io.ktor.client.HttpClient
import io.ktor.http.Url

/** L'API en ligne (docs/v1/architecture.md). Une version de test ne lui parle jamais : elle y créerait de vrais comptes. */
const val PRODUCTION_API = "https://api-serelina.candelaresi.fr"

/**
 * Ce qui change d'une app à l'autre. Chaque plateforme fabrique le sien (`androidPlatform`, `iosPlatform`,
 * `webPlatform`) et le donne à `SerelinaApp` : une injection par constructeur, comme en .NET, sans conteneur.
 *
 * @property apiBaseUrl l'adresse de l'API, sans `/` à la fin.
 * @property testBuild une version de test (debug, ou le web sur localhost).
 * @property clientName ce que l'app dit être (`ApiHeaders.CLIENT`) ; `null` sur le web, dont la session est un cookie.
 * @property tokens où ranger le jeton de session.
 * @property settings les petits réglages gardés sur l'appareil.
 * @property device ce que l'app demande à l'appareil : messagerie, partage, appareil photo.
 * @property links les liens d'e-mail et d'invitation qui ouvrent l'app, ou lui arrivent pendant qu'elle est ouverte.
 * @property lockScreen les minuteurs sur l'écran verrouillé ; rien sur le web.
 * @property httpClient fabrique le client HTTP, avec les réglages propres à la plateforme.
 */
class AppPlatform internal constructor(
    val apiBaseUrl: String,
    val testBuild: Boolean,
    internal val clientName: String?,
    internal val tokens: TokenStore,
    internal val settings: LocalSettings,
    internal val device: Device,
    internal val links: ReceivedLinks = ReceivedLinks(),
    internal val lockScreen: LockScreen = NoLockScreen,
    internal val httpClient: () -> HttpClient,
) {
    init {
        require(!testBuild || Url(apiBaseUrl).host != Url(PRODUCTION_API).host) { "Une version de test ne doit pas parler à l'API en ligne." }
    }

    /** Dans une version de test, laisse une trace d'un échec avalé : une erreur de code ressemble sinon à une panne de réseau. */
    internal fun trace(failure: Throwable) {
        // Le nom seulement : le message peut citer la réponse du serveur, donc des données de santé.
        if (testBuild) println("Serelina, appel échoué : ${failure::class.simpleName}")
    }
}

/** Le jeton de session, gardé d'un lancement à l'autre dans le stockage sécurisé du téléphone. */
internal interface TokenStore {
    /** `null` s'il n'y en a pas, ou s'il n'est pas lisible cette fois-ci. */
    fun read(): String?
    fun write(token: String)
    fun clear()
}

/** Le web : la session est dans un cookie que le code de la page ne peut pas lire. Il n'y a rien à ranger. */
internal object NoTokenStore : TokenStore {
    override fun read(): String? = null
    override fun write(token: String) = Unit
    override fun clear() = Unit
}
