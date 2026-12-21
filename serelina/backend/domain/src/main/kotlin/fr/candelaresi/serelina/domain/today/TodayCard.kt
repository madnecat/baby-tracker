package fr.candelaresi.serelina.domain.today

/**
 * Les cartes d'Aujourd'hui (api.md, « Aujourd'hui » ; H1.1 à H1.14). [code] est la valeur de l'API. [hideable] :
 * les cartes de « Modifier les cartes » (H1.10), que chacun peut masquer ou ranger ; les autres n'apparaissent que
 * quand elles servent (minuteur, fièvre, rappels, états vides) et ne se masquent pas.
 */
enum class TodayCard(val code: String, val hideable: Boolean = false) {
    TIMERS("timers"),
    FEVER("fever"),
    NO_CHILD("noChild"),
    BIRTH("birth"),
    FIRST_DAY("firstDay"),
    SUGGESTION("suggestion"),
    NIGHT_SUMMARY("nightSummary", hideable = true),
    NEXT_SLEEP("nextSleep", hideable = true),
    CONTRACTIONS_LAST_HOUR("contractionsLastHour"),
    MEDICATIONS("medications"),
    FREEZER_EXPIRING("freezerExpiring"),
    FREEZER("freezer"),
    LAST_24H("last24h", hideable = true),
    LAST_TIMES("lastTimes", hideable = true),
    UPCOMING("upcoming", hideable = true),
    ;

    companion object {
        fun parse(code: String): TodayCard? = entries.firstOrNull { it.code == code }

        val HIDEABLE: List<TodayCard> = entries.filter { it.hideable }
    }
}

/** Le moment de la journée qui règle l'ordre automatique (H1.1 matin, H1.2 journée, H1.5 nuit). */
enum class DayMoment(val code: String) { MORNING("morning"), DAY("day"), NIGHT("night") }
