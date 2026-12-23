package fr.candelaresi.serelina.ui.api

import io.ktor.http.encodeURLPathPart

/**
 * Remplit les accolades d'un chemin du contrat, dans l'ordre :
 * `ApiPaths.HOUSEHOLD_PERSON.with(householdId, personId)`.
 */
internal fun String.with(vararg values: String): String {
    val remaining = values.iterator()
    val path = Placeholder.replace(this) { remaining.next().encodeURLPathPart() }
    require(!remaining.hasNext()) { "Trop de valeurs pour $this" }
    return path
}

private val Placeholder = Regex("""\{[^{}]+\}""")
