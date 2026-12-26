package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.opening.NightPassage
import fr.candelaresi.serelina.ui.opening.NightPassageScreen
import fr.candelaresi.serelina.ui.provisional.asAtNight
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.today.TodayState
import fr.candelaresi.serelina.ui.trends.chart.BubbleArea

/** Les couleurs des onglets : le thème choisi, ou Nuit pendant la plage de nuit, avec le passage de l'un à l'autre. */
@Composable
internal fun MainTheme(passage: NightPassage, mode: ThemeMode, content: @Composable () -> Unit) {
    val dayMode = rememberDayMode(mode)
    SerelinaTheme(if (passage.night) ThemeMode.Night else dayMode) {
        NightPassageScreen(passage, (if (passage.ground) ThemeMode.Night else dayMode).colors.page.background) { BubbleArea(content) }
    }
}

/** Le thème choisi pour le jour. « Nuit », dans les Réglages provisoires, ne le change pas : il sert encore au passage. */
@Composable
private fun rememberDayMode(mode: ThemeMode): ThemeMode {
    var day by remember { mutableStateOf(if (mode == ThemeMode.Night) ThemeMode.Light else mode) }
    if (mode != ThemeMode.Night) day = mode
    return day
}

/**
 * La réponse à montrer. Le soir, le serveur ne donne plus que le bloc de nuit : l'écran de jour garde sa dernière
 * réponse, le temps de partir.
 */
@Composable
internal fun rememberShownToday(data: MainData, night: Boolean): TodayState {
    var day by remember(data.person.id) { mutableStateOf(data.today) }
    if (!data.today.night || day.night) day = data.today
    return if (night && data.person.isBorn) data.today.asAtNight(data.clock) else day
}
