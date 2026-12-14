package fr.candelaresi.serelina.app.mail

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Les deux e-mails de la v1.0, envoyés à la demande (B-103 à l'inscription, B-104 au mot de passe oublié).
 *
 * **Toujours en arrière-plan** : la route répond tout de suite, sans attendre le serveur SMTP. Ainsi
 * « mot de passe oublié » répond en autant de temps que l'adresse existe ou non (docs/v1/tests.md,
 * « Comptes »), et un serveur SMTP lent ne bloque pas une requête.
 *
 * **Pas de nouvel essai** : un envoi raté est loggé `mail.failed` en ERROR (docs/v1/logs.md) ; le parent
 * redemande le lien depuis l'app. Rien n'est gardé en file d'attente : le jeton ne quitte jamais la mémoire.
 *
 * **Le lien** porte le jeton après `#` : la partie après `#` ne part jamais vers un serveur (ni le nôtre,
 * ni Cloudflare), donc le jeton n'apparaît dans aucun log d'accès. La page web le lit et l'envoie à l'API.
 */
class TransactionalEmails(
    private val sender: EmailSender,
    private val webOrigin: String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Deux envois à la fois au plus : une rafale d'inscriptions n'ouvre pas cent connexions SMTP. */
    private val parallelSends = Semaphore(2)

    /** Après l'inscription, ou quand le parent redemande le lien de confirmation. */
    fun sendAddressVerification(to: String, displayName: String, language: EmailLanguage, token: String): Job =
        dispatch(EmailTemplates.verify(to, displayName, language, link(VERIFY_PATH, token)))

    /** Après « Mot de passe oublié », seulement si l'adresse correspond à un compte. */
    fun sendPasswordReset(to: String, displayName: String, language: EmailLanguage, token: String): Job =
        dispatch(EmailTemplates.reset(to, displayName, language, link(RESET_PATH, token)))

    private fun link(path: String, token: String): String {
        require(token.matches(TOKEN_FORMAT)) { "token must be base64url, at least 128 bits" }
        return "$webOrigin$path#token=${URLEncoder.encode(token, Charsets.UTF_8)}"
    }

    private fun dispatch(email: OutgoingEmail): Job = scope.launch {
        parallelSends.withPermit {
            val started = System.nanoTime()
            try {
                // runInterruptible : à l'arrêt de l'app, un envoi bloqué est interrompu.
                runInterruptible { sender.send(email) }
                AppLog.info(LogEvent.MAIL_SENT, *fields(email, started))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.error(LogEvent.MAIL_FAILED, e, *fields(email, started))
            }
        }
    }

    /** Le modèle, la langue et la durée. Jamais l'adresse, le prénom ni le lien (docs/v1/logs.md). */
    private fun fields(email: OutgoingEmail, started: Long) = arrayOf(
        LogField.TEMPLATE to email.template.code,
        LogField.LANGUAGE to email.language.code,
        LogField.DURATION_MS to (System.nanoTime() - started) / 1_000_000,
    )

    /**
     * À l'arrêt de l'app : on laisse aux envois en cours le temps de finir ([grace]), puis on les coupe.
     * Les délais SMTP sont de 15 s : 20 s suffisent à un envoi déjà commencé.
     */
    suspend fun close(grace: Duration = 20.seconds) {
        val running = scope.coroutineContext[Job]!!.children.toList()
        if (withTimeoutOrNull(grace) { running.joinAll() } == null) {
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    companion object {
        /** Les pages de l'app web qui lisent le jeton (C-xxx, écrans du compte). */
        const val VERIFY_PATH = "/verify-email"
        const val RESET_PATH = "/reset-password"

        /** base64url sans `=`, au moins 22 caractères = 128 bits (docs/v1/tests.md, « Liens à usage unique »). */
        private val TOKEN_FORMAT = Regex("[A-Za-z0-9_-]{22,128}")
    }
}
