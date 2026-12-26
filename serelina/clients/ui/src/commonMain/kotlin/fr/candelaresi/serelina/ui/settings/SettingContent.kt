package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLine
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.navigation.backToList
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_check
import org.jetbrains.compose.resources.stringResource

/** L'écran d'une ligne des Réglages. */
@Composable
internal fun SettingContent(kind: SettingKind, place: SettingsPlace) {
    val settings = place.settings
    when (kind) {
        SettingKind.NightRange -> NightRangeScreen(place)
        SettingKind.Language -> LanguageScreen(place)
        SettingKind.Units -> UnitsScreen(place)
        SettingKind.Appearance -> AppearanceScreen(place)
        SettingKind.Account -> AccountScreen(place)
        SettingKind.Password -> PasswordScreen(place, settings.password())
        SettingKind.Data -> DataScreen(place)
        SettingKind.Help -> HelpScreen(place)
        SettingKind.About -> AboutScreen(place, settings.serverVersion())
        SettingKind.Licences -> LicencesScreen(place)
        SettingKind.DeleteAccount -> DeleteAccountScreen(place, settings.deletion())
    }
}

/**
 * Le gabarit d'un réglage : son titre, et le retour vers la liste. À côté de la liste, le titre passe en tête du contenu
 * (planche H10.9). [back] : quand le retour mène ailleurs qu'à la liste ; il reste alors, même à côté d'elle.
 */
@Composable
internal fun SettingScreen(place: SettingsPlace, kind: SettingKind, back: BackLink? = null, content: @Composable ColumnScope.() -> Unit) {
    val title = stringResource(kind.title)
    AppScreen(title, back = back ?: place.navigator.backToList(Screen.Setting(kind))) {
        ScrollingColumn {
            if (LocalInSidePane.current) {
                if (back != null) BackLine(back)
                CardTitle(title)
            }
            content()
        }
    }
}

/** Ce qui vient d'être fait, dit sur place. */
@Composable
internal fun DoneNote(text: String?) = Appearing(text) {
    InfoNote(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_circle_check)
}
