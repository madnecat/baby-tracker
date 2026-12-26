package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.child.SexChoice
import fr.candelaresi.serelina.ui.child.ShownFeatures
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.isExpected
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.main.shownPerson
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bag_optional
import fr.candelaresi.serelina.ui.resources.child_birth_date
import fr.candelaresi.serelina.ui.resources.child_due_date
import fr.candelaresi.serelina.ui.resources.child_name
import fr.candelaresi.serelina.ui.resources.child_sex
import fr.candelaresi.serelina.ui.resources.ic_baby
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.ic_sliders_horizontal
import fr.candelaresi.serelina.ui.resources.ic_trash_2
import fr.candelaresi.serelina.ui.resources.profile_birth
import fr.candelaresi.serelina.ui.resources.profile_birth_detail
import fr.candelaresi.serelina.ui.resources.profile_features
import fr.candelaresi.serelina.ui.resources.profile_features_on
import fr.candelaresi.serelina.ui.resources.profile_reference
import fr.candelaresi.serelina.ui.resources.profile_remove
import fr.candelaresi.serelina.ui.resources.profile_remove_expected
import fr.candelaresi.serelina.ui.resources.profile_sex_note
import fr.candelaresi.serelina.ui.resources.profile_sex_note_f
import fr.candelaresi.serelina.ui.resources.profile_sex_note_m
import fr.candelaresi.serelina.ui.resources.profile_title
import fr.candelaresi.serelina.ui.resources.reference_boys
import fr.candelaresi.serelina.ui.resources.reference_girls
import fr.candelaresi.serelina.ui.resources.tab_household
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.shortDate
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Le profil d'un enfant (planches H5.3 et H5.18) : ce qui sert aux calculs, ses fonctions, et sa suppression. */
@Composable
internal fun ChildProfileScreen(personId: String, navigator: Navigator, people: People, session: HouseholdSession, onBirth: (MePerson) -> Unit) {
    val screen = Screen.Child(personId)
    val child = people.children.find { it.id == personId }
    // Supprimé, d'ici ou par l'autre parent.
    LaunchedEffect(child == null) { if (child == null) navigator.back(screen) }
    if (child == null) return
    AppScreen(stringResource(Res.string.profile_title), back = BackLink(stringResource(Res.string.tab_household)) { navigator.back(screen) }) {
        ScrollingColumn {
            Row(Modifier.padding(horizontal = Space.xs), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Avatar(shownPerson(child), size = AvatarSize.Large)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(childName(child, people), style = Serelina.type.sheetTitle)
                    CardLabel(childDetail(child, withBirth = false))
                }
            }
            if (child.isExpected) ListCard {
                ListRow(stringResource(Res.string.profile_birth), detail = stringResource(Res.string.profile_birth_detail), icon = Res.drawable.ic_baby) { onBirth(child) }
            }
            NameAndDate(child, navigator)
            SexOfChild(child, session.sex)
            GrowthReferenceRow(child, navigator)
            FeaturesRow(child, navigator)
            RemoveRow(child, navigator)
        }
    }
}

@Composable
private fun NameAndDate(child: MePerson, navigator: Navigator) = ListCard {
    ListRow(stringResource(Res.string.child_name), value = child.displayName ?: stringResource(Res.string.bag_optional), divider = true) {
        navigator.openPanel(Panel.ChildName(child.id))
    }
    ListRow(
        stringResource(if (child.isExpected) Res.string.child_due_date else Res.string.child_birth_date),
        value = (child.birthDate ?: child.dueDate)?.let { shortDate(LocalDate.parse(it)) },
    ) { navigator.openPanel(Panel.ChildDate(child.id)) }
}

/** Le sexe se change sur place : le choix est entier dans la ligne. */
@Composable
private fun SexOfChild(child: MePerson, form: ProfileForm) {
    OwnsSending(form)
    val mine = form.sentFor == child.id
    val sex = form.sent?.sex?.takeIf { mine && form.sending }?.let { code -> ChildSex.entries.find { it.code == code } } ?: child.childSex
    GroupName(stringResource(Res.string.child_sex), Modifier.padding(start = Space.xs))
    SexChoice(sex, phone = false) { if (it != child.childSex) form.change(child.id, UpdateChildRequest(sex = it.code)) }
    RefusedNote(form.problem.takeIf { mine })
    InfoNote(
        stringResource(
            when (sex) {
                ChildSex.Female -> Res.string.profile_sex_note_f
                ChildSex.Male -> Res.string.profile_sex_note_m
                ChildSex.Unspecified -> Res.string.profile_sex_note
            },
        ),
        icon = Res.drawable.ic_info,
    )
}

/** Seulement si le sexe n'est pas précisé, et une fois la question posée par Croissance (planche H4.7). */
@Composable
private fun GrowthReferenceRow(child: MePerson, navigator: Navigator) {
    val reference = child.growthReference
    if (child.childSex != ChildSex.Unspecified || reference == null) return
    ListCard {
        ListRow(
            stringResource(Res.string.profile_reference),
            value = stringResource(if (reference == ChildSex.Male.code) Res.string.reference_boys else Res.string.reference_girls),
        ) { navigator.openPanel(Panel.GrowthReference(child.id)) }
    }
}

@Composable
internal fun FeaturesRow(person: MePerson, navigator: Navigator) = ListCard {
    val count = person.features.count { it in ShownFeatures }
    ListRow(
        stringResource(Res.string.profile_features),
        icon = Res.drawable.ic_sliders_horizontal,
        value = pluralStringResource(Res.plurals.profile_features_on, count, count),
    ) { navigator.open(Screen.Features(person.id)) }
}

/** Un enfant à venir : « Retirer », sans rouge. Une grossesse peut s'arrêter (planche H5.19). */
@Composable
private fun RemoveRow(child: MePerson, navigator: Navigator) = ListCard {
    ListRow(
        if (child.isExpected) stringResource(Res.string.profile_remove_expected) else stringResource(Res.string.profile_remove, ofName(nameOf(child))),
        icon = Res.drawable.ic_trash_2,
        destructive = !child.isExpected,
        chevron = false,
    ) { navigator.openPanel(Panel.RemoveChild(child.id)) }
}
