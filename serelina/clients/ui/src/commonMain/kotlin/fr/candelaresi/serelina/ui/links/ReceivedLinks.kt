package fr.candelaresi.serelina.ui.links

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Les adresses par lesquelles le système ouvre l'app : lien d'un e-mail, invitation, bouton « Ouvrir dans l'app » du web
 * (docs/v1/emails.md, « Les liens d'app »). Chaque app y dépose les siennes, avant ou pendant l'affichage.
 */
class ReceivedLinks {
    // Une boîte à une place, comme un `Channel<T>` borné en .NET : le dernier lien attend que l'écran soit là, et n'est lu qu'une fois.
    private val waiting = Channel<String>(Channel.CONFLATED)

    internal val addresses = waiting.receiveAsFlow()

    fun receive(address: String) {
        waiting.trySend(address)
    }
}
