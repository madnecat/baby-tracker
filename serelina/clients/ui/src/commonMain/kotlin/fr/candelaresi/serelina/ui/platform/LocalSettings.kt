package fr.candelaresi.serelina.ui.platform

/**
 * De petits réglages gardés sur cet appareil : la langue choisie avant d'avoir un compte, l'annonce qu'on a fermée.
 * Jamais une donnée du foyer (un identifiant seul ne dit rien sans connexion), ni un secret (voir [TokenStore]).
 */
internal interface LocalSettings {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

internal object SettingKeys {
    const val LANGUAGE = "language"
    const val CLOSED_ANNOUNCEMENT = "closed-announcement"

    /** L'identifiant de la dernière personne affichée sur cet appareil. */
    const val DISPLAYED_PERSON = "displayed-person"
}
