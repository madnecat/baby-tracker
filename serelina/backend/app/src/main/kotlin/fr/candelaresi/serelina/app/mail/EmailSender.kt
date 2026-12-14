package fr.candelaresi.serelina.app.mail

/**
 * Ce qui envoie vraiment un e-mail. En prod : [SmtpEmailSender]. Dans les tests : un faux expéditeur
 * en mémoire qui garde les messages, pour que le test lise le lien (docs/v1/tests.md).
 *
 * [send] bloque jusqu'à ce que le serveur ait accepté le message, et lève une exception sinon.
 * On ne l'appelle jamais depuis une route : on passe par [TransactionalEmails], qui envoie en
 * arrière-plan.
 */
fun interface EmailSender {
    fun send(email: OutgoingEmail)
}
