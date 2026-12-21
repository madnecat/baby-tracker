package fr.candelaresi.serelina.domain.journal

import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.person.Feature

/**
 * Les groupes de saisies du Journal (H3.1 à H3.4) : les filtres de la liste (« Tout · Sommeil · Repas · Couches ·
 * Médic. »), les frises du jour et les types de la semaine. [code] : la valeur de l'API. [lane] : le groupe a une
 * frise (médicaments et température restent dans la liste, sans frise, H3.2) ; les sorties sont une bande à part.
 */
enum class JournalGroup(val code: String, val types: Set<EventType>, val features: Set<Feature>, val lane: Boolean) {
    SLEEP("sleep", setOf(EventType.SLEEP), setOf(Feature.SLEEP), lane = true),
    FEEDS("feeds", setOf(EventType.BREASTFEEDING, EventType.BOTTLE), setOf(Feature.BREASTFEEDING, Feature.BOTTLE), lane = true),
    DIAPERS("diapers", setOf(EventType.DIAPER), setOf(Feature.DIAPERS), lane = true),
    TUMMY_TIME("tummy_time", setOf(EventType.TUMMY_TIME), setOf(Feature.TUMMY_TIME), lane = true),
    MEDICATION("medication", setOf(EventType.MEDICATION, EventType.TEMPERATURE), setOf(Feature.MEDICATION_TEMPERATURE), lane = false),
    OUTINGS("outings", setOf(EventType.OUTING), setOf(Feature.OUTINGS), lane = false),
    CONTRACTIONS("contractions", setOf(EventType.CONTRACTION), setOf(Feature.CONTRACTIONS), lane = false),
    ;

    fun availableWith(enabled: Collection<Feature>): Boolean = features.any { it in enabled }

    companion object {
        /** Une frise par groupe, trois au plus (H3.1). */
        const val MAX_LANES = 3

        /** Les types montrés par défaut dans la semaine (H3.3 : « sommeil et repas par défaut »). */
        val WEEK_DEFAULTS: List<JournalGroup> = listOf(SLEEP, FEEDS)

        fun parse(code: String): JournalGroup? = entries.firstOrNull { it.code == code }

        fun of(type: EventType): JournalGroup = entries.first { type in it.types }
    }
}
