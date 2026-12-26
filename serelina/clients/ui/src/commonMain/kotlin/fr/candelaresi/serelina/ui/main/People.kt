package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.child.CONTRACTIONS
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.people_expected
import org.jetbrains.compose.resources.stringResource

/**
 * Les personnes du foyer qu'on peut afficher : les enfants, puis les parents qui ont un compte. Un aidant n'a que les
 * enfants.
 *
 * [caregiver] : le nom de l'aidant, quand c'est lui qui est connecté.
 */
@Immutable
internal data class People(val children: List<MePerson>, val parents: List<MePerson>, val accountId: String, val caregiver: String? = null) {
    val all get() = children + parents

    /**
     * La personne choisie ; sinon le premier enfant, ou le premier parent d'un foyer sans enfant. Un aidant sans enfant à
     * voir se voit lui-même : l'écran dit alors qu'il n'y a pas d'enfant, et ses Réglages restent ouverts.
     */
    fun shown(chosenId: String?): MePerson =
        all.find { it.id == chosenId } ?: all.firstOrNull() ?: MePerson(accountId, "adult", caregiver, accountId = accountId, features = emptyList())

    /** Le nom du compte connecté. */
    val myName: String get() = caregiver ?: parents.find(::isMe)?.displayName.orEmpty()

    fun isMe(person: MePerson) = person.accountId == accountId

    companion object {
        fun of(me: MeResponse, household: MeHousehold): People {
            val (children, adults) = household.persons.partition { it.isChild }
            return People(children, adults.filter { it.accountId != null }, me.id, me.displayName.takeIf { household.role == "caregiver" })
        }
    }
}

internal val MePerson.isChild get() = kind == "child"

/** Un parent dont la fonction « Grossesse et contractions » est activée. */
internal val MePerson.followsContractions get() = !isChild && CONTRACTIONS in features

/** Un enfant à venir : sans date de naissance, et peut-être sans prénom. */
internal val MePerson.isExpected get() = isChild && birthDate == null

/** Un enfant né : le seul à avoir des nuits, et des cartes à ranger. */
internal val MePerson.isBorn get() = isChild && !isExpected

/** Son prénom, ou « À venir » pour un enfant qui n'en a pas encore. */
@Composable
internal fun nameOf(person: MePerson): String = person.displayName ?: stringResource(Res.string.people_expected)

/** Son nom et son rond. */
@Composable
internal fun shownPerson(person: MePerson) = ShownPerson(nameOf(person), unnamed = person.displayName == null)
