package fr.candelaresi.serelina.ui.onboarding

import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.MePerson
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * L'enfant saisi sur « L'enfant », pas encore créé : il ne l'est qu'à la fin de « Ce qui sera suivi ». Revenir en
 * arrière entre les deux ne laisse donc ni doublon ni enfant à moitié rempli.
 *
 * [birthDate] ou [dueDate], jamais les deux. [name] : vide pour un enfant à venir sans prénom.
 */
@Serializable
internal data class ChildDraft(
    val name: String,
    val sex: ChildSex,
    val birthDate: LocalDate? = null,
    val dueDate: LocalDate? = null,
) {
    val expected get() = dueDate != null

    /** Cette fiche du serveur est celle de cet enfant. */
    fun describes(person: MePerson) =
        person.displayName.orEmpty() == name && person.birthDate == birthDate?.toString() && person.dueDate == dueDate?.toString()

    fun toRequest() = CreateChildRequest(name.ifBlank { null }, birthDate?.toString(), dueDate?.toString(), sex.code)
}

/** [code] : la valeur de l'API. */
@Serializable
internal enum class ChildSex(val code: String) { Female("female"), Male("male"), Unspecified("unspecified") }
