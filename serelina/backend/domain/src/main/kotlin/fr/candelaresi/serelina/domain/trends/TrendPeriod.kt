package fr.candelaresi.serelina.domain.trends

import java.time.LocalDate

/**
 * Les périodes glissantes des Tendances (H4.1) en jours calendaires du fuseau du foyer : « 7 jours » = les 6 jours
 * précédents et aujourd'hui, en cours (api.md) ; « 3 mois » = depuis le même jour il y a 3 mois, plus un.
 */
enum class TrendPeriod(val code: String) {
    DAYS_7("7d"),
    DAYS_30("30d"),
    MONTHS_3("3m"),
    ;

    fun firstDay(today: LocalDate): LocalDate = when (this) {
        DAYS_7 -> today.minusDays(6)
        DAYS_30 -> today.minusDays(29)
        MONTHS_3 -> today.minusMonths(3).plusDays(1)
    }

    companion object {
        fun parse(code: String): TrendPeriod? = entries.firstOrNull { it.code == code }
    }
}
