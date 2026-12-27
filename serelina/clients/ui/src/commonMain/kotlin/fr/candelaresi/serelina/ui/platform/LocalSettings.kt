package fr.candelaresi.serelina.ui.platform


/**
 * De petits réglages gardés sur cet appareil : la langue, l'apparence, l'annonce qu'on a fermée,
 * la plage de nuit. Jamais une donnée sur une personne (un identifiant seul ne dit rien sans connexion), ni un secret (voir [TokenStore]).
 */
internal interface LocalSettings {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

internal object SettingKeys {
    const val LANGUAGE = "language"
    /** L'apparence du compte (`light`, `dark`, `auto`), pour ouvrir l'app dans les bonnes couleurs. */
    const val THEME = "theme"
    const val CLOSED_ANNOUNCEMENT = "closed-announcement"

    /** L'identifiant de la dernière personne affichée sur cet appareil. */
    const val DISPLAYED_PERSON = "displayed-person"

    /** La dernière plage de nuit reçue, pour ouvrir l'app dans les bonnes couleurs. Vide après une déconnexion. */
    const val NIGHT_RANGE = "night-range"

    /** Le dernier foyer affiché, par compte. */
    const val LAST_HOUSEHOLD = "last-household"

    /** Les minuteurs déjà montrés sur l'écran verrouillé, par identifiant ([fr.candelaresi.serelina.ui.lockscreen.LockScreenSync]). */
    const val LOCK_SCREEN = "lock-screen"

    /** L'heure de la dernière lecture montrée sur l'écran verrouillé, par personne. */
    const val LOCK_SCREEN_READS = "lock-screen-reads"
}
