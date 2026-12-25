package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Le Journal (B-112, api.md « Journal ») : en jours **calendaires** du fuseau du foyer (minuit → minuit).
// Groupes : `sleep`, `feeds` (tétées et biberons), `diapers`, `tummy_time`, `medication` (médicaments et
// température), `outings`, `contractions`.

/** `GET …/journal/day?date=&type=` (H3.1, H3.2). */
@Serializable
data class JournalDayResponse(
    val serverNow: String,
    val date: String,
    /** Début et fin du jour (23 ou 25 h un jour de changement d'heure). */
    val from: String,
    val to: String,
    /** Une frise par groupe activé, trois au plus. */
    val lanes: List<JournalLaneResponse>,
    /** La bande des sorties (absente si la fonction n'est pas activée). */
    val outings: List<TimelineSegmentResponse>? = null,
    /** La liste, de la plus récente à la plus ancienne. */
    val entries: List<JournalEntryResponse>,
    /** Avec un filtre : ses chiffres de la journée (« 8 h 15 de sommeil · 4 sommeils »). */
    val summary: List<TrendFigureResponse> = emptyList(),
    /** Le nom des médicaments de [entries], même retirés depuis. */
    val medicationNames: List<MedicationNameResponse> = emptyList(),
)

@Serializable
data class JournalLaneResponse(val group: String, val segments: List<TimelineSegmentResponse>)

/** Une saisie de la liste ; `duringOuting` : la sortie pendant laquelle elle a commencé (« ↳ »). */
@Serializable
data class JournalEntryResponse(val event: EventResponse, val duringOuting: String? = null)

/** `GET …/journal/period?view=week|month&start=&types=|measure=` (H3.3, H3.4). */
@Serializable
data class JournalPeriodResponse(
    val serverNow: String,
    /** `week` ou `month`. */
    val view: String,
    val dates: List<String>,
    /** Semaine : sept colonnes, du lundi au dimanche. */
    val columns: List<JournalColumnResponse> = emptyList(),
    /** Semaine : sommeil, repas et couches par jour ; mois : la mesure choisie, une valeur par jour. */
    val series: List<TrendSeriesResponse> = emptyList(),
    /** Mois : la mesure (`sleep`, `feeds`, `diapers`), la moyenne du mois d'avant, le plus long sommeil de nuit. */
    val measure: String? = null,
    val previousAverage: Double? = null,
    val longestNight: JournalRecordResponse? = null,
)

@Serializable
data class JournalColumnResponse(val date: String, val segments: List<TimelineSegmentResponse>, val dots: List<JournalDotResponse>)

/** Des saisies instantanées proches réunies (un appui les détaille). */
@Serializable
data class JournalDotResponse(val at: String, val types: List<String>, val eventIds: List<String>)

@Serializable
data class JournalRecordResponse(val date: String, val minutes: Long)
