package fr.candelaresi.serelina.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Les tests seulement. */
private val LocalLanguage = staticCompositionLocalOf { Locale.getDefault().language }

@Composable
internal actual fun currentLanguage(): String = LocalLanguage.current

@Composable
internal actual fun provideLanguage(language: String): ProvidedValue<*> {
    Locale.setDefault(Locale.forLanguageTag(language))
    return LocalLanguage provides language
}
