package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.household.activeFeatures
import fr.candelaresi.serelina.ui.household.bornText
import fr.candelaresi.serelina.ui.household.childDetail
import fr.candelaresi.serelina.ui.household.childName
import fr.candelaresi.serelina.ui.household.roleText
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.main.shownPerson
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.ListDetail
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.navigation.isBeside
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.app_name
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.ic_life_buoy
import fr.candelaresi.serelina.ui.resources.ic_shield_check
import fr.candelaresi.serelina.ui.resources.ic_sliders_horizontal
import fr.candelaresi.serelina.ui.resources.people_settings
import fr.candelaresi.serelina.ui.resources.profile_features
import fr.candelaresi.serelina.ui.resources.settings_boy
import fr.candelaresi.serelina.ui.resources.settings_girl
import fr.candelaresi.serelina.ui.resources.settings_help_detail
import fr.candelaresi.serelina.ui.resources.settings_not_medical
import fr.candelaresi.serelina.ui.resources.settings_pick
import fr.candelaresi.serelina.ui.resources.settings_profile_of
import fr.candelaresi.serelina.ui.resources.settings_version
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.dayText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** Les Réglages (planches H6.1, H6.2, H6.12 et H10.9) : une ligne, un écran. */
@Composable
internal fun SettingsScreen(place: SettingsPlace) {
    val navigator = place.navigator
    val back = BackLink(stringResource(navigator.tab.label)) { navigator.back(Screen.Settings) }
    // Avec la barre latérale, on en sort par un onglet : aucun n'est allumé.
    val sidebar = LocalScreenContext.current.person == null
    AppScreen(stringResource(Res.string.people_settings), back = back.takeUnless { sidebar }) {
        ListDetail(placeholder = { Card(Modifier.fillMaxWidth()) { CardHint(stringResource(Res.string.settings_pick)) } }) {
            ScrollingColumn {
                PersonGroup(place)
                PreferencesGroup(place)
                AccountGroup(place)
                SerelinaGroup(place)
                LeavingGroup(place)
                Text(
                    stringResource(Res.string.settings_not_medical),
                    Modifier.fillMaxWidth().padding(vertical = Space.s),
                    color = Serelina.colors.text2,
                    textAlign = TextAlign.Center,
                    style = Serelina.type.label,
                )
                TestChoices(place)
            }
        }
    }
}

/** La personne affichée : sa fiche et ses fonctions. Un aidant n'y a pas accès. */
@Composable
private fun PersonGroup(place: SettingsPlace) {
    val person = place.person
    val profile = when {
        place.isCaregiver -> return
        person.isChild -> Screen.Child(person.id)
        else -> Screen.Member(person.accountId ?: return)
    }
    val name = if (person.isChild) childName(person, place.people) else nameOf(person)
    SettingsGroup(name) {
        ListRow(
            if (person.isChild && person.displayName != null) stringResource(Res.string.settings_profile_of, ofName(name)) else name,
            detail = if (person.isChild) childSummary(person) else roleText(InviteRole.Parent.code),
            mark = { Avatar(shownPerson(person), size = AvatarSize.Row) },
            divider = true,
            selected = place.navigator.isBeside(profile),
        ) { place.navigator.choose(profile) }
        val features = Screen.Features(person.id)
        ListRow(
            stringResource(Res.string.profile_features),
            icon = Res.drawable.ic_sliders_horizontal,
            value = activeFeatures(person),
            selected = place.navigator.isBeside(features),
        ) { place.navigator.choose(features) }
    }
}

/** « née le 2 sept. · fille », ou « prévue le 14 janv. ». */
@Composable
private fun childSummary(child: MePerson): String {
    val birth = child.birthDate?.let(LocalDate::parse) ?: return childDetail(child)
    val sex = when (child.childSex) {
        ChildSex.Female -> stringResource(Res.string.settings_girl)
        ChildSex.Male -> stringResource(Res.string.settings_boy)
        ChildSex.Unspecified -> null
    }
    return listOfNotNull(stringResource(bornText(child.childSex), dayText(birth)), sex).joinToString(SEPARATOR)
}

@Composable
private fun SerelinaGroup(place: SettingsPlace) = SettingsGroup(stringResource(Res.string.app_name)) {
    SettingRow(place, SettingKind.Data, Res.drawable.ic_shield_check)
    SettingRow(place, SettingKind.Help, Res.drawable.ic_life_buoy, detail = stringResource(Res.string.settings_help_detail))
    SettingRow(place, SettingKind.About, Res.drawable.ic_info, value = stringResource(Res.string.settings_version, APP_VERSION), divider = false)
}

/** Un groupe de lignes, son nom au-dessus. */
@Composable
internal fun SettingsGroup(title: String, rows: @Composable ColumnScope.() -> Unit) {
    GroupName(title, Modifier.padding(start = Space.xs, top = Space.s))
    ListCard(content = rows)
}

/** La ligne d'un réglage. [onOpen] : avant de l'ouvrir. */
@Composable
internal fun SettingRow(
    place: SettingsPlace,
    kind: SettingKind,
    icon: DrawableResource,
    text: String = stringResource(kind.title),
    value: String? = null,
    detail: String? = null,
    divider: Boolean = true,
    destructive: Boolean = false,
    onOpen: () -> Unit = {},
) {
    val screen = Screen.Setting(kind)
    ListRow(text, detail = detail, value = value, icon = icon, divider = divider, destructive = destructive, selected = place.navigator.isBeside(screen)) {
        onOpen()
        place.navigator.choose(screen)
    }
}
