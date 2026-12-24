package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.menuPressArea
import fr.candelaresi.serelina.ui.components.pressArea
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.onboarding.CONTRACTIONS
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.resources.ic_settings
import fr.candelaresi.serelina.ui.resources.people_children
import fr.candelaresi.serelina.ui.resources.people_contractions
import fr.candelaresi.serelina.ui.resources.people_due
import fr.candelaresi.serelina.ui.resources.people_due_f
import fr.candelaresi.serelina.ui.resources.people_parents
import fr.candelaresi.serelina.ui.resources.people_running_feed
import fr.candelaresi.serelina.ui.resources.people_running_outing
import fr.candelaresi.serelina.ui.resources.people_running_sleep
import fr.candelaresi.serelina.ui.resources.people_settings
import fr.candelaresi.serelina.ui.resources.people_you
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.Age
import fr.candelaresi.serelina.ui.time.ageText
import fr.candelaresi.serelina.ui.time.dayAndMonth
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * « Afficher » : les enfants, les parents, puis Réglages. Un aidant ne voit que les enfants. [menu] : le menu serré de la
 * barre latérale (planche H10.8) ; sinon le contenu d'une feuille ou du panneau, avec ses filets (planche H5.7).
 */
@Composable
internal fun PeopleList(data: MainData, menu: Boolean, onPerson: (MePerson) -> Unit, onSettings: () -> Unit) = Column(Modifier.fillMaxWidth()) {
    Group(Res.string.people_children, data.people.children, data, menu, onPerson)
    Group(Res.string.people_parents, data.people.parents, data, menu, onPerson)
    Box(Modifier.padding(top = Space.xs)) { ListDivider() }
    Row(
        Modifier.fillMaxWidth().padding(top = Space.xs).heightIn(min = Sizes.touch).rowPress(menu, Modifier.clickable(role = Role.Button, onClick = onSettings)),
        Arrangement.spacedBy(Space.m),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.width(avatarSize(menu).diameter), Alignment.Center) { Icon(Res.drawable.ic_settings, label = null, size = 20.dp, color = Serelina.colors.text2) }
        Text(stringResource(Res.string.people_settings), Modifier.weight(1f), style = Serelina.type.body)
        if (!menu) Icon(Res.drawable.ic_chevron_right, label = null, size = 18.dp, color = Serelina.colors.text2)
    }
}

/** Le voile d'une ligne, et la marge de son contenu, la même que celle des titres de groupe. */
private fun Modifier.rowPress(menu: Boolean, press: Modifier) = if (menu) menuPressArea(press) else pressArea(press).padding(horizontal = Space.xs)

private fun avatarSize(menu: Boolean) = if (menu) AvatarSize.Small else AvatarSize.Medium

@Composable
private fun Group(label: StringResource, persons: List<MePerson>, data: MainData, menu: Boolean, onPerson: (MePerson) -> Unit) {
    if (persons.isEmpty()) return
    Text(
        stringResource(label),
        Modifier.padding(horizontal = if (menu) Space.m else Space.xs, vertical = 6.dp).semantics { heading() },
        color = Serelina.colors.text2,
        style = if (menu) Serelina.type.label else Serelina.type.labelStrong,
    )
    persons.forEachIndexed { index, person ->
        if (!menu && index > 0) ListDivider()
        PersonRow(person, person.id == data.person.id, detailOf(person, data), menu) { onPerson(person) }
    }
}

@Composable
private fun PersonRow(person: MePerson, selected: Boolean, detail: String, menu: Boolean, onClick: () -> Unit) {
    val shown = shownPerson(person)
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.row)
            // La coche et le gras disent qui est affiché. Un fond gris passerait pour le survol d'une autre ligne.
            .rowPress(menu, Modifier.clickable(role = Role.Button, onClick = onClick).semantics { this.selected = selected })
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(shown, size = avatarSize(menu))
        Column(Modifier.weight(1f)) {
            Text(shown.name, style = if (selected) Serelina.type.button else Serelina.type.body)
            if (detail.isNotEmpty()) Text(detail, color = Serelina.colors.text2, style = Serelina.type.label)
        }
        if (selected) Icon(Res.drawable.ic_check, label = null, size = 20.dp)
    }
}

/** « 11 semaines · tétée en cours », « prévu le 14 janv. », « vous · contractions ». */
@Composable
private fun detailOf(person: MePerson, data: MainData): String {
    val today = data.clock.today()
    val birth = person.birthDate?.let(LocalDate::parse)
    val due = person.dueDate?.let(LocalDate::parse)
    val parts = when {
        birth != null -> listOf(ageText(Age.of(birth, today)), runningNow(person, data))
        person.isChild -> listOf(due?.let { stringResource(if (person.childSex == ChildSex.Female) Res.string.people_due_f else Res.string.people_due, dayAndMonth(it)) })
        else -> listOf(
            stringResource(Res.string.people_you).takeIf { data.people.isMe(person) },
            stringResource(Res.string.people_contractions).takeIf { CONTRACTIONS in person.features },
        )
    }
    return parts.filterNotNull().joinToString(SEPARATOR)
}

/** Seulement pour la personne affichée : on ne sait rien des minuteurs des autres sans les demander. */
@Composable
private fun runningNow(person: MePerson, data: MainData): String? {
    val timer = data.today.today?.takeIf { it.personId == person.id }?.timers?.inTimerOrder()?.firstOrNull() ?: return null
    return when (timer.kind) {
        EventKind.Breastfeeding -> stringResource(Res.string.people_running_feed)
        EventKind.Sleep -> stringResource(Res.string.people_running_sleep)
        EventKind.Outing -> stringResource(Res.string.people_running_outing)
        else -> null
    }
}
