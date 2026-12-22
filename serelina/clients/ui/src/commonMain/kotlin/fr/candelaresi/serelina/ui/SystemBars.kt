package fr.candelaresi.serelina.ui

/**
 * La couleur des icônes du système posées sur l'app : l'heure et la batterie en haut, la barre d'Android en bas.
 *
 * L'écran sait s'il est clair ou sombre ; seule la coquille de chaque plateforme peut changer ces icônes.
 */
data class SystemBars(val lightTopIcons: Boolean, val lightBottomIcons: Boolean) {
    companion object {
        /** Sur le dégradé de marque : Indigo en haut, Sable en bas, le même en thème clair et sombre. */
        val Welcome = SystemBars(lightTopIcons = true, lightBottomIcons = false)

        /** Sur un écran ordinaire : des icônes claires sur un thème sombre, et l'inverse. */
        fun of(darkTheme: Boolean) = SystemBars(lightTopIcons = darkTheme, lightBottomIcons = darkTheme)
    }
}
