package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.person.Feature

/**
 * Les graphiques des Tendances (api.md « Tendances et croissance », H4.1 à H4.5). [code] est la valeur de l'API ;
 * [features] : il n'apparaît que si l'une d'elles est activée pour la personne (H4.5 : « seules les fonctions
 * activées pour l'enfant apparaissent »). La croissance (OMS) est une carte de la liste (H4.5) que l'on place et
 * range comme les autres, mais ses données ont leur propre route (`…/growth`, B-109) : ici, ni série ni chiffre.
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
    GROWTH("growth", setOf(Feature.GROWTH)),
    ;

    fun availableWith(enabled: Collection<Feature>): Boolean = features.any { it in enabled }

    companion object {
        fun parse(code: String): TrendChart? = entries.firstOrNull { it.code == code }

        /**
         * Les graphiques par défaut (design/decisions.md : sommeil, repas, couches ; H4.1 « trois graphiques », la
         * température reste dans les « Disponibles » de H4.5). « Nuit et siestes » et « Croissance » s'ajoutent quand
         * leur fonction, qui n'est pas d'office, est activée.
         * Une personne sans aucun d'eux (une fiche adulte) voit ce qu'elle a : la température.
         */
        val DEFAULTS: List<TrendChart> = listOf(SLEEP, NIGHT_AND_NAPS, FEEDS, DIAPERS, GROWTH)

        /**
         * Ceux de [chosen] (ou des défauts), limités aux fonctions activées ; le catalogue (H4.5) : tous ceux-là. Le
         * choix vaut pour toutes les personnes du compte : s'il ne donne rien pour celle-ci (sa fiche adulte), ses
         * graphiques par défaut (décision de Thomas du 21 déc.).
         */
        fun displayed(chosen: List<TrendChart>?, enabled: Collection<Feature>): List<TrendChart> {
            val available = entries.filter { it.availableWith(enabled) }
            chosen?.filter { it in available }?.takeIf { it.isNotEmpty() }?.let { return it }
            return DEFAULTS.filter { it in available }.ifEmpty { available }
        }
    }
}
