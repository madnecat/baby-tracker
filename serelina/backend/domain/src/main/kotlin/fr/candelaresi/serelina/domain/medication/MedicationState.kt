package fr.candelaresi.serelina.domain.medication

import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.time.Duration
import java.time.Instant

/**
 * Où en est un médicament (H2.13 « possible depuis 14:00 », « prochaine dose possible à 17:30 », « 1 fois
 * par jour · pas encore aujourd'hui ») : calculé par le serveur à partir des **heures réelles** des prises.
 *
 * Repère indicatif, pas un avis médical : le serveur ne refuse jamais une dose (api.md), il dit seulement
 * [canGiveNow].
 */
data class MedicationState(
    val canGiveNow: Boolean,
    /** Quand une dose redevient possible ; vide si rien ne l'attend (jamais donné, « à la demande » sans maximum). Peut être passé. */
    val nextPossibleAt: Instant?,
    /** Les prises des dernières 24 h. */
    val dosesLast24h: Int,
    /** Seulement pour une prise par jour : déjà donné aujourd'hui (jour du fuseau du foyer). */
    val givenToday: Boolean?,
    val lastGivenAt: Instant?,
    /** Les prises des dernières 24 h, de la plus récente à la plus ancienne (aperçu de l'app, H2.14). */
    val recentDoses: List<Instant>,
)

private val DAY: Duration = Duration.ofHours(24)

/**
 * L'état à [now]. [doses] : les heures de prise de cette fiche, au moins celles des [MedicationDoses.LOOKBACK]
 * dernières heures et la plus récente, dans n'importe quel ordre ; deux prises à la même heure comptent deux fois.
 *
 * La prochaine dose est la plus tardive de ces limites :
 * - intervalle : dernière prise + intervalle ;
 * - maximum sur 24 h atteint : la N-ième prise la plus récente (N = le maximum), + 24 h : c'est quand il ne
 *   restera que N − 1 prises dans la fenêtre ;
 * - une prise par jour déjà donnée aujourd'hui : minuit du lendemain (fuseau du foyer).
 */
fun Medication.stateAt(doses: List<Instant>, now: Instant, timezone: HouseholdTimezone): MedicationState {
    val sorted = doses.sortedDescending()
    val last = sorted.firstOrNull()
    val window = sorted.filter { it > now.minus(DAY) }
    val byInterval = intervalMinutes?.let { minutes -> last?.plus(Duration.ofMinutes(minutes.toLong())) }
    val byMaximum = maxDosesPer24h?.takeIf { window.size >= it }?.let { window[it - 1].plus(DAY) }
    val givenToday = if (daily) sorted.any { timezone.dateOf(it) == timezone.today(now) } else null
    val byDay = if (givenToday == true) timezone.startOfNextDay(now) else null
    val next = listOfNotNull(byInterval, byMaximum, byDay).maxOrNull()
    return MedicationState(
        canGiveNow = next == null || !next.isAfter(now),
        nextPossibleAt = next,
        dosesLast24h = window.size,
        givenToday = givenToday,
        lastGivenAt = last,
        recentDoses = window,
    )
}

/** Combien de prises passées lire pour calculer un état. */
object MedicationDoses {
    /** 24 h de fenêtre, plus un jour de fuseau qui peut en durer 25 (heure d'hiver). */
    val LOOKBACK: Duration = Duration.ofHours(26)
}
