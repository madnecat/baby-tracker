package fr.candelaresi.serelina.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.first
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

/** La clé où iOS range la langue choisie pour une app ; il la relit aussi au lancement suivant. */
private const val APPLE_LANGUAGES = "AppleLanguages"

private val LocalLanguage = staticCompositionLocalOf { NSLocale.preferredLanguages.first() as String }

@Composable
internal actual fun currentLanguage(): String = LocalLanguage.current.substringBefore('-')

@Composable
internal actual fun provideLanguage(language: String): ProvidedValue<*> {
    NSUserDefaults.standardUserDefaults.setObject(listOf(language), APPLE_LANGUAGES)
    return LocalLanguage provides language
}
