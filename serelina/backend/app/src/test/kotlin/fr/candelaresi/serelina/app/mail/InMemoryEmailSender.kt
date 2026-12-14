package fr.candelaresi.serelina.app.mail

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Le faux expéditeur des tests (docs/v1/tests.md, « Les e-mails ») : il garde les messages en mémoire,
 * pour que le test lise le lien. B-103 et B-104 s'en servent pour suivre un parcours complet.
 */
class InMemoryEmailSender : EmailSender {
    private val messages = CopyOnWriteArrayList<OutgoingEmail>()

    /** Remplacer pour simuler un serveur SMTP en panne. */
    @Volatile
    var failure: Exception? = null

    val sent: List<OutgoingEmail> get() = messages.toList()

    override fun send(email: OutgoingEmail) {
        failure?.let { throw it }
        messages += email
    }

    /** Le jeton du lien du dernier e-mail envoyé à [to] (ce que le parent trouverait en cliquant). */
    fun lastTokenFor(to: String): String =
        messages.last { it.to == to }.text.lineSequence()
            .first { it.contains("#token=") }
            .substringAfter("#token=").trim()
}
