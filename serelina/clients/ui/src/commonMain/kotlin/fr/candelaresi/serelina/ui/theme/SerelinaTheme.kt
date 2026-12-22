package fr.candelaresi.serelina.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Le thème des apps. Pour l'instant, il ne règle que l'onde au toucher ; couleurs et typographie viennent
 * avec C-202 (Design system en Compose).
 *
 * `CompositionLocalProvider` donne une valeur à tout ce qui est affiché dedans, comme un `CascadingValue` de Blazor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerelinaTheme(content: @Composable () -> Unit) {
    MaterialTheme {
        CompositionLocalProvider(
            LocalRippleConfiguration provides if (platformHasRipple) RippleConfiguration() else null,
            content = content,
        )
    }
}

/**
 * L'onde Material au toucher : le standard d'Android et du web, pas celui d'iOS (design/decisions.md, K2).
 *
 * `expect` annonce une déclaration que chaque plateforme fournit avec `actual`, un peu comme une méthode
 * `partial` dont le corps serait dans un projet par plateforme.
 */
internal expect val platformHasRipple: Boolean
