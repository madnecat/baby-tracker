package fr.candelaresi.serelina.ui.platform

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

@Composable
internal actual fun currentLanguage(): String = LocalConfiguration.current.locales[0].language

@Composable
internal actual fun provideLanguage(language: String): ProvidedValue<*> {
    val configuration = Configuration(LocalConfiguration.current)
    val locale = Locale.forLanguageTag(language)
    // Les textes de Compose se lisent dans la langue par défaut du programme.
    Locale.setDefault(locale)
    configuration.setLocale(locale)
    return LocalConfiguration provides configuration
}
