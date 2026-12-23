package fr.candelaresi.serelina.ui.platform

/**
 * De petits réglages gardés sur cet appareil : la langue choisie avant d'avoir un compte, l'annonce qu'on a fermée.
 * Jamais une donnée du foyer, ni un secret (voir [TokenStore]).
 */
internal interface LocalSettings {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

internal object SettingKeys {
    const val LANGUAGE = "language"
    const val CLOSED_ANNOUNCEMENT = "closed-announcement"
}
