package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.contract.ApiJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

/** De qui parle une carte, et quel compte l'a ouverte : tout ce qu'il faut pour la refaire sans que l'app soit ouverte. */
@Serializable
internal data class LockScreenOwner(val accountId: String, val householdId: String, val personId: String, val personName: String)

/**
 * Ce que fait un bouton. Il voyage en texte dans la carte, et revient à l'appui, parfois dans une app relancée pour lui.
 *
 * [action] : une action de minuteur de l'API, ou [START]. [side] : le côté voulu. [serverAhead] : l'avance du serveur sur cet appareil, en
 * millisecondes.
 */
@Serializable
internal data class LockScreenPress(
    val owner: LockScreenOwner,
    val cardId: String,
    val eventId: String,
    val action: String,
    val side: String? = null,
    val serverAhead: Long = 0,
) {
    fun encode(): String = ApiJson.encodeToString(serializer(), this)

    companion object {
        /** Commencer une contraction. Son identifiant est déjà choisi : un double appui n'en crée qu'une. */
        const val START = "start"

        /** `null` : une carte d'une autre version de l'app. */
        fun decode(text: String): LockScreenPress? = try {
            ApiJson.decodeFromString(serializer(), text)
        } catch (_: SerializationException) {
            null
        }
    }
}
