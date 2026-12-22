package fr.candelaresi.serelina.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** Les trois thèmes de la charte. La nuit est un thème à part : sombre, même quand l'app est en clair. */
internal enum class ThemeMode(internal val colors: SerelinaColors) {
    Light(LightColors),
    Dark(DarkColors),
    Night(NightColors),
}

// Des valeurs données à tout ce qui est affiché dedans, comme un `CascadingValue` de Blazor.
private val LocalColors = staticCompositionLocalOf { LightColors }
private val LocalSurface = staticCompositionLocalOf { LightColors.page }
private val LocalType = staticCompositionLocalOf<SerelinaType> { error("SerelinaTheme manque autour de cet écran") }

/** Le thème en cours : `Serelina.colors.text`, `Serelina.type.title`… */
internal object Serelina {
    val colors: SerelinaColors
        @Composable @ReadOnlyComposable get() = LocalColors.current

    /** Les couleurs de l'endroit où l'on est : l'écran, ou une carte. */
    val surface: SurfaceColors
        @Composable @ReadOnlyComposable get() = LocalSurface.current

    val type: SerelinaType
        @Composable @ReadOnlyComposable get() = LocalType.current
}

/**
 * Le thème des apps : couleurs, police et effet d'appui.
 *
 * Material reste dessous, pour l'onde, les textes et la feuille. Ses couleurs sont remplacées par les nôtres :
 * les textes et la feuille ne sortent pas en violet. Ce n'est pas un filet de sécurité : un écran ne prend que nos
 * composants.
 *
 * [pressFeedback] ne se donne que dans un test ou la page de démonstration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SerelinaTheme(
    mode: ThemeMode = ThemeMode.Light,
    pressFeedback: PressFeedback = platformPressFeedback,
    content: @Composable () -> Unit,
) {
    val colors = mode.colors
    val type = rememberSerelinaType()
    val selection = remember(colors) { TextSelectionColors(colors.text, colors.text.copy(alpha = 0.12f)) }
    MaterialTheme(colorScheme = remember(colors) { materialColors(colors) }, motionScheme = SerelinaMotion) {
        CompositionLocalProvider(
            LocalColors provides colors,
            LocalSurface provides colors.page,
            LocalType provides type,
            LocalContentColor provides colors.text,
            LocalTextStyle provides type.body,
            LocalTextSelectionColors provides selection,
            LocalIndication provides if (pressFeedback == PressFeedback.Fade) FadeIndication else ripple(),
            LocalRippleConfiguration provides if (pressFeedback == PressFeedback.Fade) null else RippleConfiguration(),
            content = content,
        )
    }
}

/** Donne à [content] les couleurs d'une carte. Pour [Card][fr.candelaresi.serelina.ui.components.Card] et la feuille. */
@Composable
internal fun OnCard(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalSurface provides Serelina.colors.card,
        LocalContentColor provides Serelina.colors.text,
        content = content,
    )
}

private fun materialColors(colors: SerelinaColors) = (if (colors.isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = colors.primary,
    onPrimary = colors.onPrimary,
    background = colors.page.background,
    onBackground = colors.text,
    surface = colors.page.background,
    onSurface = colors.text,
    onSurfaceVariant = colors.text2,
    outline = colors.line,
    outlineVariant = colors.line,
    error = colors.alert,
    onError = colors.onAlert,
    scrim = colors.scrim,
    // L'infobulle de la poignée d'une feuille, à la souris.
    inverseSurface = colors.primary,
    inverseOnSurface = colors.onPrimary,
)
