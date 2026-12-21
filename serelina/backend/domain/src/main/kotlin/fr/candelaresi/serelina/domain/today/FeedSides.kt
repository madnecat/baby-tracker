package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.event.BreastfeedingDetails
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.Side
import java.time.Duration
import java.time.Instant

/**
 * Les côtés d'une tétée vus par Aujourd'hui (B-112) : le dernier côté donné (« droite · il y a 40 min ») et le côté
 * à proposer ensuite (H1.5, le + : `suggestedSide`). Règle de la 0.20 (`suggestNextSide`) : un seul côté → l'autre ;
 * les deux → l'autre que le premier de cette tétée ; plus de 12 h après la fin, plus de suggestion (alterner ne
 * veut plus rien dire).
 */
object FeedSides {
    val SUGGESTION_MAX_AGE: Duration = Duration.ofHours(12)

    /** Le côté donné en dernier : le côté en cours d'un minuteur, sinon d'après le temps de chaque côté. */
    fun lastSide(feed: Event): Side? {
        val details = feed.details as? BreastfeedingDetails ?: return null
        details.currentSide?.let { return it }
        val single = singleSide(details)
        return when {
            single != null -> single
            bothSides(details) -> details.firstSide?.other()
            else -> details.firstSide
        }
    }

    /** Le côté à proposer après la tétée finie [lastFinished], ou `null` (aucune, trop ancienne, côtés inconnus). */
    fun suggestedNext(lastFinished: Event?, now: Instant): Side? {
        val ended = lastFinished?.endedAt ?: return null
        if (Duration.between(ended, now) > SUGGESTION_MAX_AGE) return null
        val details = lastFinished.details as? BreastfeedingDetails ?: return null
        return (singleSide(details) ?: details.firstSide)?.other()
    }

    private fun singleSide(details: BreastfeedingDetails): Side? {
        val sides = details.sides ?: return null
        return when {
            sides.leftSeconds > 0 && sides.rightSeconds == 0 -> Side.LEFT
            sides.rightSeconds > 0 && sides.leftSeconds == 0 -> Side.RIGHT
            else -> null
        }
    }

    private fun bothSides(details: BreastfeedingDetails): Boolean =
        details.sides?.let { it.leftSeconds > 0 && it.rightSeconds > 0 } ?: false
}
