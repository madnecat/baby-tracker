package fr.candelaresi.serelina.ui.child

import fr.candelaresi.serelina.contract.MePerson
import kotlinx.serialization.Serializable

/** [code] : la valeur de l'API. */
@Serializable
internal enum class ChildSex(val code: String) { Female("female"), Male("male"), Unspecified("unspecified") }

internal val MePerson.childSex: ChildSex get() = ChildSex.entries.find { it.code == sex } ?: ChildSex.Unspecified
