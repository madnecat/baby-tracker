package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.pressArea
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.appearance_auto_note
import fr.candelaresi.serelina.ui.resources.appearance_night_note
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.ic_moon
import fr.candelaresi.serelina.ui.resources.units_imperial_list
import fr.candelaresi.serelina.ui.resources.units_intro
import fr.candelaresi.serelina.ui.resources.units_metric_list
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.units.Units
import org.jetbrains.compose.resources.stringResource

// Les choix du compte : un appui, et toute l'app change.

/** « Langue » (planche H6.6). */
@Composable
internal fun LanguageScreen(place: SettingsPlace) = SettingScreen(place, SettingKind.Language) {
    val current = AppLanguage.of(currentLanguage())
    ListCard(Modifier.selectableGroup()) {
        AppLanguage.entries.forEachIndexed { index, language ->
            if (index > 0) ListDivider()
            val chosen = language == current
            val choose = Modifier.selectable(chosen, role = Role.RadioButton) { if (!chosen) place.settings.preferences.choose(language) }
            Row(Modifier.fillMaxWidth().heightIn(min = Sizes.row).pressArea(choose), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
                Text(language.label, Modifier.weight(1f), style = Serelina.type.body)
                if (chosen) Icon(Res.drawable.ic_check, label = null, size = 20.dp)
            }
        }
    }
    RefusedNote(place.settings.preferences.problem)
}

/** « Unités » (planche H6.5) : une seule préférence. */
@Composable
internal fun UnitsScreen(place: SettingsPlace) = SettingScreen(place, SettingKind.Units) {
    val preferences = place.settings.preferences
    CardLabel(stringResource(Res.string.units_intro))
    SegmentedControl(Units.entries.map { stringResource(it.label) }, preferences.units.ordinal, { preferences.choose(Units.entries[it]) }, Modifier.fillMaxWidth(), fill = true)
    CardLabel(stringResource(if (preferences.units == Units.Metric) Res.string.units_metric_list else Res.string.units_imperial_list))
    RefusedNote(preferences.problem)
}

/** « Apparence » (planche H6.6). La nuit n'est pas un choix : elle suit la plage de nuit. */
@Composable
internal fun AppearanceScreen(place: SettingsPlace) = SettingScreen(place, SettingKind.Appearance) {
    val preferences = place.settings.preferences
    SegmentedControl(ThemeChoice.entries.map { stringResource(it.label) }, preferences.theme.ordinal, { preferences.choose(ThemeChoice.entries[it]) }, Modifier.fillMaxWidth(), fill = true)
    RefusedNote(preferences.problem)
    CardLabel(stringResource(Res.string.appearance_auto_note))
    InfoNote(stringResource(Res.string.appearance_night_note), icon = Res.drawable.ic_moon)
}
