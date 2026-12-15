package fr.candelaresi.serelina.domain.account

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.days

/**
 * Combien de temps dure une session (docs/v1/api.md, « Authentification »).
 *
 * Pas d'expiration courte : on ne veut pas être déconnecté à 3 h du matin. Une session dure tant
 * qu'elle sert, et expire après 90 jours sans usage, comme dans la 0.20.
 */
object SessionRules {
    val IDLE_LIFETIME: Duration = 90.days

    /**
     * La date d'expiration n'est repoussée qu'une fois par heure au plus : pas une écriture en base à
     * chaque requête. Une session expire donc entre 90 jours et 90 jours et 1 heure après son dernier usage.
     */
    val REFRESH_EVERY: Duration = 1.hours

    /** Vrai s'il est temps de repousser l'expiration d'une session utilisée pour la dernière fois à [lastUsedMillis]. */
    fun needsRefresh(lastUsedMillis: Long, nowMillis: Long): Boolean =
        nowMillis - lastUsedMillis >= REFRESH_EVERY.inWholeMilliseconds
}
