package fr.candelaresi.serelina.ui.child

import kotlinx.serialization.Serializable

/** [code] : la valeur de l'API. */
@Serializable
internal enum class ChildSex(val code: String) { Female("female"), Male("male"), Unspecified("unspecified") }
