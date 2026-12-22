package fr.candelaresi.serelina.legacy

/** Les tables reprises par l'import. [label] sert aux messages : « events, ligne 12 ». */
enum class LegacyTable(val label: String) {
    USERS("users"),
    CHILD("child"),
    EVENTS("events"),
    GROWTH("growth_measurements"),
    FREEZER("freezer_bags"),
}

/** Une ligne de la 0.20 qui empêche l'import. [reason] ne recopie jamais une valeur du fichier. */
data class Problem(val table: LegacyTable, val row: Long?, val reason: String) {
    override fun toString(): String = listOfNotNull(table.label, row?.let { "ligne $it" }).joinToString(", ") + " : $reason"
}

/** Levée pendant la conversion d'une ligne, et rattrapée par [Problems.collect]. [reason] : jamais une valeur du fichier. */
internal class Rejected(val reason: String) : RuntimeException(reason, null, false, false)

internal fun reject(reason: String): Nothing = throw Rejected(reason)

/** Tout ce qui empêche l'import d'un foyer : la conversion continue après un refus, pour tout montrer en une fois. */
internal class Problems {
    private val found = mutableListOf<Problem>()
    val all: List<Problem> get() = found

    fun add(table: LegacyTable, row: Long?, reason: String) {
        found += Problem(table, row, reason)
    }

    /** Le résultat de [convert] ; `null` si la ligne est refusée (le refus est noté). */
    fun <T : Any> collect(table: LegacyTable, row: Long?, convert: () -> T?): T? = try {
        convert()
    } catch (e: Rejected) {
        add(table, row, e.reason)
        null
    }
}
