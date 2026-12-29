package fr.candelaresi.serelina.ui.platform

/** Le pays réglé sur l'appareil (`FR`, `US`), qui ne dépend pas de la langue de l'app. `null` : inconnu. */
internal expect fun deviceRegion(): String?
