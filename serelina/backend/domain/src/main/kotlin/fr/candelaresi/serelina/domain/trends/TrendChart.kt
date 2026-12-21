package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.person.Feature

/**
 * Les graphiques des Tendances (api.md « Tendances et croissance », H4.1 à H4.5). [code] est la valeur de l'API ;
 * [features] : il n'apparaît que si l'une d'elles est activée pour la personne (H4.5 : « seules les fonctions
 * activées pour l'enfant apparaissent »). La croissance (OMS) a sa propre route (`…/growth`, B-109).
 */
enum class TrendChart(val code: String, val features: Set<Feature>) {
    SLEEP("sleep", setOf(Feature.SLEEP)),
    FEEDS("feeds", setOf(Feature.BREASTFEEDING, Feature.BOTTLE)),
    DIAPERS("diapers", setOf(Feature.DIAPERS)),
    NIGHT_AND_NAPS("night_and_naps", setOf(Feature.NIGHT_AND_NAPS)),
    BOTTLE_VOLUMES("bottle_volumes", setOf(Feature.BOTTLE)),
    WAKE_WINDOWS("wake_windows", setOf(Feature.SLEEP)),
    BREAST_SIDES("breast_sides", setOf(Feature.BREASTFEEDING)),
    TEMPERATURE("temperature", setOf(Feature.MEDICATION_TEMPERATURE)),
    TUMMY_TIME("tummy_time", setOf(Feature.TUMMY_TIME)),
    ;

    fun availableWith(enabled: Collection<Feature>): Boolean = features.any { it in enabled }

    companion object {
        fun parse(code: String): TrendChart? = entries.firstOrNull { it.code == code }

        /**
         * Les graphiques par défaut (design/decisions.md : sommeil, repas, couches ; H4.1). Une fiche adulte n'a
         * que la température. « Nuit et siestes » s'ajoute quand la fonction est activée (suggestion H4.3).
         */
        val DEFAULTS: List<TrendChart> = listOf(SLEEP, NIGHT_AND_NAPS, FEEDS, DIAPERS, TEMPERATURE)

        /** Ceux de [chosen] (ou des défauts), limités aux fonctions activées ; le catalogue (H4.5) : tous ceux-là. */
        fun displayed(chosen: List<TrendChart>?, enabled: Collection<Feature>): List<TrendChart> =
            (chosen ?: DEFAULTS).filter { it.availableWith(enabled) }
    }
}
