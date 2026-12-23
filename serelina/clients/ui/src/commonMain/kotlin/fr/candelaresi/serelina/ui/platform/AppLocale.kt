package fr.candelaresi.serelina.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue

/** Le code de la langue affichée : `fr`, `en`. */
@Composable
internal expect fun currentLanguage(): String

/**
 * Affiche tout ce qui est dedans dans la langue [language], au lieu de celle de l'appareil.
 *
 * Compose lit la langue du système et n'offre pas encore de la changer pour une seule app : ceci suit la méthode de sa
 * documentation (« Manage local resource environment »). `expect` : chaque plateforme a sa façon.
 */
@Composable
internal expect fun provideLanguage(language: String): ProvidedValue<*>
