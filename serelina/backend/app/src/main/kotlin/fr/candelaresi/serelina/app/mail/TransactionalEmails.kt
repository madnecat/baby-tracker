package fr.candelaresi.serelina.app.mail

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Les e-mails de la v1.0, envoyés à la demande (B-103 à l'inscription, B-104 au mot de passe oublié).
 * Appeler avec des arguments nommés : trois textes se suivent, il est facile d'en inverser deux.
 *
 * **Toujours en arrière-plan** : la route répond tout de suite, sans attendre le serveur SMTP. Cela
 * supprime l'écart de temps dû au SMTP entre une adresse connue et une inconnue (le reste du travail
 * de la route doit aussi être le même dans les deux cas : c'est à B-103 et B-104 d'y veiller).
 *
 * **Pas de nouvel essai, file bornée** : un envoi raté est loggé `mail.failed` en ERROR (docs/v1/logs.md) ;
 * le parent redemande le lien depuis l'app. Le jeton n'est écrit ni sur disque ni dans une file
 * durable : seul son hachage est en base.
 *
 * **Le lien** porte le jeton après `#` : cette partie ne part jamais vers un serveur (ni le nôtre,
 * ni Cloudflare), donc le jeton n'apparaît dans aucun log d'accès. L'app (lien d'app) ou la page web
 * le lit et l'envoie à l'API.
 */
class TransactionalEmails(
    private val sender: EmailSender,
    private val webOrigin: String,
    /** Au-delà, un nouvel e-mail est refusé (`mail.failed`, raison `queue_full`) : la mémoire reste bornée. */
    private val maxPending: Int = 100,
) {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + Dispatchers.IO)

    /** Deux envois à la fois au plus : une rafale d'inscriptions n'ouvre pas cent connexions SMTP. */
    private val parallelSends = Semaphore(2)

    /** Les e-mails pas encore partis (en cours ou en attente), pour les compter et les nommer à l'arrêt. */
    private val pending = ConcurrentHashMap<Job, OutgoingEmail>()

    /** Après l'inscription, ou quand le parent redemande le lien de confirmation. */
    fun sendAddressVerification(to: EmailAddress, displayName: String, language: EmailLanguage, token: String): Job =
        dispatch(EmailTemplates.verify(to.value, displayName, language, link(VERIFY_PATH, token)))

    /** Après « Mot de passe oublié », seulement si l'adresse correspond à un compte. */
    fun sendPasswordReset(to: EmailAddress, displayName: String, language: EmailLanguage, token: String): Job =
        dispatch(EmailTemplates.reset(to.value, displayName, language, link(RESET_PATH, token)))

    /** Inscription sur une adresse qui a déjà un compte confirmé : pas de jeton, un lien vers « Mot de passe oublié ? ». */
    fun sendAccountExists(to: EmailAddress, displayName: String, language: EmailLanguage): Job =
        dispatch(EmailTemplates.accountExists(to.value, displayName, language, "$webOrigin$FORGOT_PASSWORD_PATH"))

    private fun link(path: String, token: String): String {
        require(EmailToken.isWellFormed(token)) { "token must be base64url, at least 128 bits" }
        // Le jeton est déjà vérifié (base64url) : rien à encoder.
        return "$webOrigin$path#token=$token"
    }

    private fun dispatch(email: OutgoingEmail): Job {
        if (pending.size >= maxPending) {
            AppLog.error(LogEvent.MAIL_FAILED, null, *fields(email), LogField.REASON to "queue_full")
            return Job().apply { complete() }
        }
        // LAZY : on l'inscrit dans `pending` avant qu'il démarre, pour qu'il ne puisse pas finir avant.
        val send = scope.launch(start = CoroutineStart.LAZY) {
            val started = System.nanoTime()
            try {
                parallelSends.withPermit {
                    runInterruptible { sender.send(email) }
                }
                AppLog.info(LogEvent.MAIL_SENT, *fields(email), LogField.DURATION_MS to elapsedMs(started))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.error(LogEvent.MAIL_FAILED, e, *fields(email), LogField.DURATION_MS to elapsedMs(started))
            }
        }
        pending[send] = email
        send.invokeOnCompletion { pending.remove(send) }
        send.start()
        return send
    }

    /** Le modèle et la langue. Jamais l'adresse, le prénom ni le lien (docs/v1/logs.md). */
    private fun fields(email: OutgoingEmail) = arrayOf(
        LogField.TEMPLATE to email.template.code,
        LogField.LANGUAGE to email.language.code,
    )

    private fun elapsedMs(started: Long) = (System.nanoTime() - started) / 1_000_000

    /**
     * À l'arrêt de l'app : les e-mails en cours ou en attente ont [grace] pour partir. Ceux qui restent
     * sont loggés `mail.failed` (raison `shutdown`) puis abandonnés, sans attendre : un envoi bloqué
     * dans une lecture réseau ne se laisse pas interrompre, et la JVM s'arrête quand même.
     *
     * Budget d'arrêt (B-116) : Ktor 20 s au plus, puis [grace] 5 s : 25 s, sous les 30 s de docker compose.
     */
    suspend fun close(grace: Duration = 5.seconds) {
        withTimeoutOrNull(grace) { job.children.toList().joinAll() }
        for (email in pending.values) {
            AppLog.error(LogEvent.MAIL_FAILED, null, *fields(email), LogField.REASON to "shutdown")
        }
        job.cancel()
    }

    companion object {
        /** Les pages qui lisent le jeton : liens d'app (App Links, Universal Links) ou, à défaut, le site. */
        const val VERIFY_PATH = "/verify-email"
        const val RESET_PATH = "/reset-password"
        const val FORGOT_PASSWORD_PATH = "/forgot-password"
    }
}
