@file:OptIn(ExperimentalWasmJsInterop::class)

package fr.candelaresi.serelina.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Compose lit `navigator.languages`, que le navigateur ne laisse pas changer : on met la langue choisie à sa place, pour
 * cette page seulement.
 */
private fun overrideLanguage(language: String): Unit = js(
    """{
    Object.defineProperty(navigator, 'languages', { configurable: true, get: () => [language] });
    document.documentElement.setAttribute('lang', language);
}""",
)

private fun browserLanguage(): String = js("navigator.languages[0] || navigator.language")

private val LocalLanguage = staticCompositionLocalOf { browserLanguage() }

@Composable
internal actual fun currentLanguage(): String = LocalLanguage.current.substringBefore('-')

@Composable
internal actual fun provideLanguage(language: String): ProvidedValue<*> {
    overrideLanguage(language)
    return LocalLanguage provides language
}
