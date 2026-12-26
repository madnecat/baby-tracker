package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.child.CONTRACTIONS
import fr.candelaresi.serelina.ui.child.PersonFeature
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.SwitchRow
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.main.isExpected
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLine
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.backToList
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.features_before_birth
import fr.candelaresi.serelina.ui.resources.features_child
import fr.candelaresi.serelina.ui.resources.features_daily
import fr.candelaresi.serelina.ui.resources.features_health
import fr.candelaresi.serelina.ui.resources.features_meals
import fr.candelaresi.serelina.ui.resources.features_note
import fr.candelaresi.serelina.ui.resources.features_parent
import fr.candelaresi.serelina.ui.resources.features_screen
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val ChildGroups = listOf(
    Res.string.features_meals to listOf(PersonFeature.Breastfeeding, PersonFeature.Bottle),
    Res.string.features_daily to listOf(PersonFeature.Diapers, PersonFeature.Sleep, PersonFeature.NightAndNaps, PersonFeature.Outings, PersonFeature.TummyTime),
    Res.string.features_health to listOf(PersonFeature.Medication, PersonFeature.Growth),
)

/** « Fonctions » d'un enfant (planche H6.3) ou d'un parent (planche H6.13). Chaque interrupteur s'applique tout de suite. */
@Composable
internal fun FeaturesListScreen(personId: String, navigator: Navigator, people: People, switches: FeatureSwitches) {
    val screen = Screen.Features(personId)
    val person = people.all.find { it.id == personId }
    LaunchedEffect(person == null) { if (person == null) navigator.back(screen) }
    LaunchedEffect(Unit) { switches.opened() }
    if (person == null) return
    val name = if (person.isChild) childName(person, people) else nameOf(person)
    // Depuis la fiche, le retour y ramène ; depuis les Réglages, il mène à leur liste.
    val fromProfile = remember { !navigator.isChosen(screen) }
    val back = if (fromProfile) BackLink(name) { navigator.back(screen) } else navigator.backToList(screen)
    AppScreen(stringResource(Res.string.features_screen), back = back) {
        ScrollingColumn {
            // À côté de la liste, l'écran n'a pas d'en-tête : le retour mène à la fiche, au même endroit.
            if (LocalInSidePane.current) {
                if (fromProfile) BackLine(back)
                CardTitle(stringResource(Res.string.features_screen))
            }
            CardLabel(stringResource(if (person.isChild) Res.string.features_child else Res.string.features_parent, name))
            RefusedNote(switches.problem)
            if (person.isChild) ChildGroups.forEach { (title, features) -> FeatureGroup(title, features, person, switches) } else ParentGroups(person, people, switches)
            InfoNote(stringResource(Res.string.features_note), icon = Res.drawable.ic_info)
        }
    }
}

@Composable
private fun ParentGroups(person: MePerson, people: People, switches: FeatureSwitches) {
    FeatureGroup(Res.string.features_health, listOf(PersonFeature.Medication), person, switches)
    // Désactivée ici même, la ligne reste : un second appui la rallume.
    val shown = rememberSaveable { CONTRACTIONS in person.features }
    if (shown || CONTRACTIONS in person.features || people.children.any { it.isExpected }) {
        FeatureGroup(Res.string.features_before_birth, listOf(PersonFeature.Contractions), person, switches)
    }
}

@Composable
private fun FeatureGroup(title: StringResource, features: List<PersonFeature>, person: MePerson, switches: FeatureSwitches) {
    GroupName(stringResource(title), Modifier.padding(start = Space.xs, top = Space.s))
    ListCard {
        features.forEachIndexed { index, feature ->
            if (index > 0) ListDivider()
            val possible = feature.needs == null || switches.isOn(person, feature.needs)
            SwitchRow(
                stringResource(feature.label),
                possible && switches.isOn(person, feature.code),
                { switches.set(person, feature.code, it) },
                detail = feature.detail?.let { stringResource(it) },
                enabled = possible,
            )
        }
    }
}
