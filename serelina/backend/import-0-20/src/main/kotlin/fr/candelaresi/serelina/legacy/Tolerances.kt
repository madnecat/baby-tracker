package fr.candelaresi.serelina.legacy

/** Ce que l'import laisse ou raccourcit sans s'arrêter (migration-0.20.md) : compté, pour que l'essai le montre. */
enum class Tolerance(val label: String) {
    NOTE_LEFT("notes de température ou de sortie, laissées dans l'archive"),
    LOCATION_CUT("lieux de sortie coupés à 100 caractères"),
    TAGS_REDUCED("tétées à plusieurs étiquettes, réduites à la plus parlante"),
    PAUSES_CHANGED("tétées dont une pause était illisible, vide ou en double"),
    INTERVAL_DROPPED("médicaments sans intervalle : il était hors des bornes de la v1.0 (15 min à 92 jours)"),
}

internal class Tolerances {
    private val counts = sortedMapOf<Tolerance, Int>()
    val all: Map<Tolerance, Int> get() = counts

    fun count(tolerance: Tolerance) {
        counts.merge(tolerance, 1, Int::plus)
    }
}
