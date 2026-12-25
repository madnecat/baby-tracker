package fr.candelaresi.serelina.ui.time

import kotlin.time.Clock
import kotlinx.datetime.toLocalDateTime

/** De 21 h à 6 h : une supposition, la plage du foyer vient avec la première réponse. */
internal fun isUsuallyNight(hour: Int) = hour >= 21 || hour < 6

/** De 8 h à 19 h, aucune plage de nuit ordinaire. Entre les deux, on ne sait pas : mieux vaut trop sombre. */
internal fun mayBeNight(hour: Int, wasNight: Boolean) = isUsuallyNight(hour) || (wasNight && hour !in 8..18)

/** L'heure de cet appareil, quand on ne connaît pas encore le foyer. */
internal fun isUsuallyNightHere(clock: Clock = Clock.System) =
    isUsuallyNight(clock.now().toLocalDateTime(timeZones.get(deviceTimeZone())).hour)
