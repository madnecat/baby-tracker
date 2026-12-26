package fr.candelaresi.serelina.ui.household

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.child.ShownFeatures
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.household_born
import fr.candelaresi.serelina.ui.resources.household_born_f
import fr.candelaresi.serelina.ui.resources.household_born_m
import fr.candelaresi.serelina.ui.resources.household_expected_number
import fr.candelaresi.serelina.ui.resources.household_of
import fr.candelaresi.serelina.ui.resources.invite_role_caregiver
import fr.candelaresi.serelina.ui.resources.invite_role_parent
import fr.candelaresi.serelina.ui.resources.people_due
import fr.candelaresi.serelina.ui.resources.people_due_f
import fr.candelaresi.serelina.ui.resources.profile_features_on
import fr.candelaresi.serelina.ui.text.listText
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.time.Age
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.ageText
import fr.candelaresi.serelina.ui.time.shortDate
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** « Le foyer de Léa », au-dessus du titre ; `null` tant qu'aucun enfant n'a de prénom (planche H5.1). */
@Composable
internal fun householdOverline(people: People): String? {
    val names = people.children.mapNotNull { it.displayName }
    return if (names.isEmpty()) null else stringResource(Res.string.household_of, ofName(listText(names)))
}

/** Le nom d'un enfant dans le Foyer : des jumeaux sans prénom sont « À venir · 1 » et « À venir · 2 » (planche H5.18). */
@Composable
internal fun childName(child: MePerson, people: People): String {
    val unnamed = people.children.filter { it.displayName == null }
    return if (child.displayName == null && unnamed.size > 1) stringResource(Res.string.household_expected_number, unnamed.indexOfFirst { it.id == child.id } + 1) else nameOf(child)
}

/** « 3 mois · née le 2 sept. 2026 », ou « prévu le 15 juil. 2027 ». */
@Composable
internal fun childDetail(child: MePerson, withBirth: Boolean = true): String {
    val birth = child.birthDate?.let(LocalDate::parse)
    val due = child.dueDate?.let(LocalDate::parse)
    return when {
        birth != null -> listOfNotNull(
            ageText(Age.of(birth, LocalHouseholdClock.current.today())),
            if (withBirth) stringResource(bornText(child.childSex), shortDate(birth)) else null,
        ).joinToString(SEPARATOR)
        due != null -> stringResource(if (child.childSex == ChildSex.Female) Res.string.people_due_f else Res.string.people_due, shortDate(due))
        else -> ""
    }
}

internal fun bornText(sex: ChildSex) = when (sex) {
    ChildSex.Female -> Res.string.household_born_f
    ChildSex.Male -> Res.string.household_born_m
    ChildSex.Unspecified -> Res.string.household_born
}

/** « 7 actives » : ses fonctions à la carte. */
@Composable
internal fun activeFeatures(person: MePerson): String = person.features.count { it in ShownFeatures }.let { pluralStringResource(Res.plurals.profile_features_on, it, it) }

/** « Parent », « Aidant ». */
@Composable
internal fun roleText(role: String): String = stringResource(if (role == InviteRole.Parent.code) Res.string.invite_role_parent else Res.string.invite_role_caregiver)
