package fr.candelaresi.serelina.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.appearance_auto
import fr.candelaresi.serelina.ui.resources.appearance_dark
import fr.candelaresi.serelina.ui.resources.appearance_light
import fr.candelaresi.serelina.ui.resources.ic_globe
import fr.candelaresi.serelina.ui.resources.ic_languages
import fr.candelaresi.serelina.ui.resources.ic_moon
import fr.candelaresi.serelina.ui.resources.ic_ruler
import fr.candelaresi.serelina.ui.resources.ic_sun_moon
import fr.candelaresi.serelina.ui.resources.settings_night_value
import fr.candelaresi.serelina.ui.resources.settings_preferences
import fr.candelaresi.serelina.ui.resources.settings_timezone
import fr.candelaresi.serelina.ui.resources.units_imperial
import fr.candelaresi.serelina.ui.resources.units_metric
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.cityName
import fr.candelaresi.serelina.ui.units.Units
import org.jetbrains.compose.resources.stringResource

/** « Préférences » : la plage de nuit et le fuseau sont ceux du foyer, donc aux parents ; le reste est à chacun. */
@Composable
internal fun PreferencesGroup(place: SettingsPlace) = SettingsGroup(stringResource(Res.string.settings_preferences)) {
    val preferences = place.settings.preferences
    if (!place.isCaregiver) HouseholdRows(place)
    // L'échec d'un choix d'avant ne doit pas s'afficher dans l'écran qu'on ouvre.
    SettingRow(place, SettingKind.Language, Res.drawable.ic_languages, value = AppLanguage.of(currentLanguage()).label, onOpen = preferences::opened)
    SettingRow(place, SettingKind.Units, Res.drawable.ic_ruler, value = stringResource(preferences.units.label), onOpen = preferences::opened)
    SettingRow(
        place,
        SettingKind.Appearance,
        Res.drawable.ic_sun_moon,
        value = stringResource(preferences.theme.label),
        divider = false,
        onOpen = preferences::opened,
    )
}

@Composable
private fun HouseholdRows(place: SettingsPlace) {
    val answer by place.household.reader.household.collectAsStateWithLifecycle()
    val household = answer.value
    SettingRow(
        place,
        SettingKind.NightRange,
        Res.drawable.ic_moon,
        value = household?.let { stringResource(Res.string.settings_night_value, it.nightStart, it.nightEnd) },
    )
    ListRow(
        stringResource(Res.string.settings_timezone),
        value = cityName(household?.timezone ?: LocalHouseholdClock.current.timeZone.id),
        icon = Res.drawable.ic_globe,
        divider = true,
    ) { place.navigator.openPanel(Panel.TimeZone) }
}

internal val Units.label
    get() = when (this) {
        Units.Metric -> Res.string.units_metric
        Units.Imperial -> Res.string.units_imperial
    }

internal val ThemeChoice.label
    get() = when (this) {
        ThemeChoice.Light -> Res.string.appearance_light
        ThemeChoice.Dark -> Res.string.appearance_dark
        ThemeChoice.Auto -> Res.string.appearance_auto
    }
