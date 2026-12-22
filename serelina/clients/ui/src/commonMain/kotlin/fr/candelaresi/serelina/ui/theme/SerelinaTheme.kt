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
internal fun SerelinaTheme(content: @Composable () -> Unit) {
    MaterialTheme {
        CompositionLocalProvider(
            LocalRippleConfiguration provides if (platformHasRipple) RippleConfiguration() else null,
            content = content,
        )
    }
}
