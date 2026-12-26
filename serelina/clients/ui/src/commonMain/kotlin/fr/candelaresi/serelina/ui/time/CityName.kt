package fr.candelaresi.serelina.ui.time

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.platform.currentLanguage

/** La ville d'un fuseau, dans la langue de l'app : « Londres » pour `Europe/London`. */
@Composable
internal fun cityName(timeZone: String): String = localizedCity(timeZone, currentLanguage()) ?: lastPart(timeZone)

/** La ville d'après l'identifiant, donc en anglais : « New York » pour `America/New_York`. */
internal fun lastPart(timeZone: String): String = timeZone.substringAfterLast('/').replace('_', ' ')

/** Le nom que donne le système ; `null` là où il n'en a pas. */
internal expect fun localizedCity(timeZone: String, language: String): String?
