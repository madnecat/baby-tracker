package fr.candelaresi.serelina.ui.log

import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** Quand cela s'est passé : « Maintenant », « −10 min », ou une heure de la roue. */
@Serializable
internal sealed interface Moment {
    /** L'heure à noter, si on enregistre à [now]. */
    fun at(now: Instant): Instant

    /** Compté au moment d'enregistrer, et non à l'ouverture de la feuille. */
    @Serializable
    data class Ago(val minutes: Int) : Moment {
        override fun at(now: Instant) = now - minutes.minutes
    }

    /** Choisie sur la roue de « Autre… ». */
    @Serializable
    data class At(val time: Instant) : Moment {
        override fun at(now: Instant) = time
    }

    companion object {
        val Now = Ago(0)

        /** Les pastilles de « Quand ». */
        val When = listOf(0, 10, 30)

        private val WheelStep = 5.minutes

        /** Au-delà, une saisie avec une durée s'ajoute depuis le Journal. */
        private val WheelReach = 24.hours

        /** Les heures de la roue, de la plus ancienne à la dernière heure ronde passée. */
        fun wheelTimes(now: Instant): List<Instant> {
            val last = now.epochSeconds - now.epochSeconds.mod(WheelStep.inWholeSeconds)
            val count = (WheelReach / WheelStep).toInt()
            return List(count + 1) { Instant.fromEpochSeconds(last - (count - it) * WheelStep.inWholeSeconds) }
        }
    }
}
