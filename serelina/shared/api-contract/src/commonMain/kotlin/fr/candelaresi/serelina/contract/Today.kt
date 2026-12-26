package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// `GET /v1/households/{householdId}/persons/{personId}/today` (B-112, api.md « Aujourd'hui ») : tout l'écran en une
// réponse. `cards` donne l'ordre des cartes à afficher ; chaque carte présente a son champ du même nom. Un champ
// absent = carte absente. Instants en ISO 8601 UTC, heures du jour en `HH:MM` (fuseau du foyer).

@Serializable
data class TodayResponse(
    val serverNow: String,
    val personId: String,
    /** `day` ou `night` (pendant la plage de nuit : fond Nuit, H1.5). */
    val mode: String,
    /** `morning`, `day` ou `night` : le moment qui règle l'ordre automatique. */
    val moment: String,
    /** Les codes des cartes à afficher, dans l'ordre : `timers`, `fever`, `noChild`, `birth`, `firstDay`, `suggestion`, `nightSummary`, `nextSleep`, `contractionsLastHour`, `medications`, `freezerExpiring`, `freezer`, `last24h`, `lastTimes`, `upcoming`. */
    val cards: List<String>,
    val timers: List<EventResponse>? = null,
    val fever: FeverCard? = null,
    val birth: BirthCard? = null,
    val suggestion: SuggestionCard? = null,
    val nightSummary: NightSummaryCard? = null,
    val nextSleep: NextSleepCard? = null,
    val contractionsLastHour: ContractionsLastHourCard? = null,
    val medications: List<MedicationResponse>? = null,
    val freezerExpiring: List<FreezerBagResponse>? = null,
    val freezer: FreezerSummary? = null,
    val last24h: Last24hCard? = null,
    val lastTimes: LastTimesCard? = null,
    val upcoming: List<UpcomingDose>? = null,
    /** En mode nuit seulement (H1.5). */
    val night: NightModeResponse? = null,
    /** Les valeurs probables du + (H2.1, H2.2), toujours là. */
    val quickEntry: QuickEntryResponse,
)

/** « Fièvre en cours » (H1.3) : la mesure récente (moins de 6 h) et la dernière prise des 24 h. Aucun seuil. */
@Serializable
data class FeverCard(val tenthsC: Int, val measuredAt: String, val lastDose: DoseResponse? = null)

/** Une prise de médicament : le nom de la fiche (l'app traduit un nom suggéré d'après `presetKey`), l'heure, la dose. */
@Serializable
data class DoseResponse(
    val medicationId: String? = null,
    val name: String? = null,
    val presetKey: String? = null,
    val givenAt: String,
    val doseAmount: Double? = null,
    val doseUnit: String? = null,
)

/** Un enfant à venir (H7.10). */
@Serializable
data class BirthCard(val dueDate: String? = null)

/** Une fonction à proposer une seule fois (H1.6, H4.3) : `night_and_naps`, avec la plage de nuit du foyer. */
@Serializable
data class SuggestionCard(val key: String, val nightStart: String, val nightEnd: String)

/** Le résumé de la nuit (H1.1), et « cette nuit » du mode nuit (H1.5). La nuit appartient au matin où elle finit. */
@Serializable
data class NightSummaryCard(
    val morning: String,
    val from: String,
    val to: String,
    val sleepMinutes: Long,
    val wakings: Int,
    val longestSleepMinutes: Long,
    val feeds: Int,
    val diapers: Int,
    val medications: Int,
)

/**
 * « Prochain sommeil » (H1.1, H1.2) : toujours une **estimation**, logique de la 0.20 sans refonte. `state` :
 * `awake` (prochain sommeil entre `from` et `to`, vers `point`), `asleep` (réveil probable entre `from` et `to`),
 * `overdue` (passé la fenêtre habituelle : jamais de compte à rebours négatif), `unknown` (pas assez de sommeils
 * notés, minuteur oublié, ou rien de noté depuis un jour : « Une estimation apparaît après quelques sommeils notés »).
 */
@Serializable
data class NextSleepCard(
    val state: String,
    /** `sleep` (pas encore de rythme), `nap` ou `night`. */
    val kind: String? = null,
    val from: String? = null,
    val to: String? = null,
    val point: String? = null,
    /** Réveillé depuis (« éveillée depuis 40 min »). */
    val lastWakeAt: String? = null,
    val asleepSince: String? = null,
    /** Endormi plus longtemps que d'habitude. */
    val pastTypical: Boolean = false,
    /** `low`, `medium` ou `high`. */
    val confidence: String,
    /** Fondée sur les données de l'enfant (au moins 3 observations), sinon sur un repère d'âge. */
    val personal: Boolean,
    val samples: Int,
    /** 1 sans rythme, 2 une vraie nuit, 3 des siestes régulières. */
    val phase: Int,
    /** `disturbed`, `nap-transition`, `missing-logs`, `stale-history`, `suspect-running-sleep`. */
    val flags: List<String> = emptyList(),
)

/** « Dernière heure » des contractions (H8.1) : la fenêtre, la série en cours (« Depuis 02:15 · 18 contractions »), la dernière. */
@Serializable
data class ContractionsLastHourCard(
    val lastHour: ContractionWindowResponse,
    val seriesStartedAt: String? = null,
    val seriesCount: Int? = null,
    /** Les écarts de la série en cours (« écart 11 → 5 min ») ; absents avec une seule contraction. */
    val seriesGaps: ContractionSpreadResponse? = null,
    val last: ContractionResponse? = null,
)

/** Un morceau de frise : une saisie coupée aux bornes ; `from` = `to` pour une saisie instantanée. */
@Serializable
data class TimelineSegmentResponse(val eventId: String, val type: String, val from: String, val to: String, val running: Boolean = false)

/** « Dernières 24 h » (H1.2, H1.14) : la frise glissante, ses compteurs et les dernières saisies (2 pour un enfant, 3 pour un adulte). */
@Serializable
data class Last24hCard(
    val from: String,
    val segments: List<TimelineSegmentResponse>,
    val feeds: Int,
    val diapers: Int,
    val sleepMinutes: Long,
    val medications: Int,
    val temperatures: Int,
    val latest: List<EventResponse>,
    /** Le nom des médicaments donnés dans [latest], même retirés de la liste depuis. */
    val medicationNames: List<MedicationNameResponse> = emptyList(),
)

/** Le nom d'une fiche de médicament ; l'app traduit un nom suggéré d'après `presetKey`. */
@Serializable
data class MedicationNameResponse(val id: String, val name: String, val presetKey: String? = null)

/** « Dernières fois » (H1.1, H1.11) : seulement pour les fonctions activées. */
@Serializable
data class LastTimesCard(
    val breastfeeding: EventResponse? = null,
    /** Le dernier côté donné (« droite · il y a 40 min »). */
    val breastfeedingSide: String? = null,
    val bottle: EventResponse? = null,
    val diaper: EventResponse? = null,
    /** Le dernier réveil (« réveillée à 13:50 », H1.11). */
    val wokeAt: String? = null,
    /** Les médicaments une fois par jour pas encore donnés aujourd'hui (« Vitamine D · à donner »). */
    val medicationsDue: List<MedicationResponse> = emptyList(),
)

/** « À venir » (H1.2) : la prochaine dose possible d'un médicament (« Paracétamol · possible à 19:50 »). */
@Serializable
data class UpcomingDose(val medicationId: String, val name: String, val presetKey: String? = null, val possibleAt: String)

/** Le mode nuit (H1.5) : la dernière tétée, le côté suggéré, la nuit en une ligne. */
@Serializable
data class NightModeResponse(
    /** Le dernier repas : tétée ou biberon (le plus récent des deux). */
    val lastFeed: EventResponse? = null,
    val lastFeedSide: String? = null,
    val suggestedSide: String? = null,
    val tonight: NightSummaryCard? = null,
)

/** Le + pré-rempli (H2.1, H2.2, H2.20) : les saisies activées et leurs valeurs probables. */
@Serializable
data class QuickEntryResponse(
    /** Les types de saisies activés pour cette personne. */
    val types: List<String>,
    val suggestedSide: String? = null,
    val lastBottleMl: Int? = null,
    val lastWakeAt: String? = null,
    val medicationsDue: List<String> = emptyList(),
    val lastTemperatureTenthsC: Int? = null,
    /** « Congeler une poche » (parents, quelle que soit la personne) : le numéro suivant et la quantité de la dernière poche. */
    val freezerNextReference: Int? = null,
    val freezerLastQuantityMl: Int? = null,
)
