package fr.candelaresi.serelina.ui.theme

import androidx.compose.runtime.Composable

/** L'apparence choisie par le compte. La nuit n'en est pas une : ses couleurs suivent la plage de nuit du foyer. */
internal enum class ThemeChoice(val code: String) {
    Light("light"),
    Dark("dark"),

    /** Suit l'appareil. */
    Auto("auto"),
    ;

    companion object {
        /** [code] : `MeResponse.theme`, absent en Auto. */
        fun of(code: String?) = entries.find { it.code == code } ?: Auto
    }
}

/** Les couleurs de ce choix, à cet instant. */
@Composable
internal fun ThemeChoice.mode(): ThemeMode = when (this) {
    ThemeChoice.Light -> ThemeMode.Light
    ThemeChoice.Dark -> ThemeMode.Dark
    ThemeChoice.Auto -> if (deviceInDarkTheme()) ThemeMode.Dark else ThemeMode.Light
}

/** L'appareil est-il en thème sombre ? */
@Composable
internal expect fun deviceInDarkTheme(): Boolean
