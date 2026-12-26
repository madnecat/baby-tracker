package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.ui.event.EventKind
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** Le pas des poignées et des roues. Aussi la durée la plus courte qu'on dessine. */
internal val SlotStep = 5.minutes

/** Ce que montre la frise agrandie, au moins : serrée pour une saisie courte, sinon ses deux poignées se cachent. */
private fun minZoom(length: Duration) = when {
    length == Duration.ZERO -> 6
    length < 15.minutes -> 2
    length < 30.minutes -> 4
    else -> 6
}

/**
 * Les heures d'une saisie, pendant qu'on les règle. Aucune heure future, jamais la fin avant le début.
 *
 * [end] : `null` pour une saisie instantanée, ou un minuteur en cours ([running]), dont seul le début se règle.
 */
@Serializable
@Immutable
internal data class Slot(val kind: EventKind, val start: Instant, val end: Instant? = null, val running: Boolean = false) {
    /** Une saisie instantanée : une seule heure. */
    val single get() = end == null && !running

    /** Une contraction finie : elle se déplace d'un bloc, et sa durée se règle à part. Ses heures sont trop proches pour deux poignées. */
    val byLength get() = kind == EventKind.Contraction && end != null

    /** Une contraction se place à la minute, sans perdre ses secondes. Le reste, à 5 min près. */
    val step get() = if (kind == EventKind.Contraction) 1.minutes else SlotStep

    private fun snapped(time: Instant) = if (kind == EventKind.Contraction) start + step * ((time - start) / step).roundToInt() else time.rounded()

    /** La durée la plus courte. Une saisie de moins de 5 min ne s'allonge pas toute seule. */
    private val shortest get() = if (end == null) SlotStep else minOf(SlotStep, end - start)

    fun shownEnd(now: Instant): Instant = end ?: if (running) maxOf(start, now) else start

    fun startingAt(time: Instant, now: Instant): Slot {
        val latest = if (end == null) now else end - shortest
        return copy(start = minOf(snapped(time), latest))
    }

    fun endingAt(time: Instant, now: Instant): Slot =
        if (end == null) this else copy(end = maxOf(minOf(time.rounded(), now), start + shortest))

    /** La même durée, ailleurs. */
    fun movedTo(time: Instant, now: Instant): Slot {
        if (end == null) return startingAt(time, now)
        val length = end - start
        val moved = minOf(snapped(time), now - length)
        return copy(start = moved, end = moved + length)
    }

    fun lasting(length: Duration, now: Instant): Slot = if (end == null) this else copy(end = minOf(start + length, now))

    /** Les autres saisies du même type déjà notées à ces heures-là. */
    fun overlapped(marks: List<Mark>, now: Instant): List<Mark> =
        if (single) emptyList() else marks.filter { it.kind == kind && it.from < shownEnd(now) && it.end(now) > start }

    /** Ce que montre la frise agrandie : 6 h le plus souvent, plus pour une longue nuit, avec le créneau au milieu, sauf près de [now]. */
    fun zoom(now: Instant): DaySpan {
        val shownEnd = shownEnd(now)
        // Pair, pour que les heures écrites dessous tombent juste.
        val length = shownEnd - start
        val hours = maxOf(minZoom(length), if (length < 1.hours) 0 else length.inWholeHours.toInt() + 3).let { it + it % 2 }
        val middle = start + (shownEnd - start) / 2
        // Peu d'heures à venir : on ne peut pas y aller.
        val from = minOf((middle - hours.hours / 2).hourStart(), (now + 30.minutes).hourStart() + 1.hours - hours.hours)
        return DaySpan(from, from + hours.hours)
    }

    companion object {
        /**
         * Le créneau dessiné d'un doigt sur une frise, de [from] à [to] dans un sens ou dans l'autre. Il s'arrête à la saisie
         * voisine. `null` : on part d'une saisie déjà notée, ou d'après maintenant.
         */
        fun drawn(kind: EventKind, from: Instant, to: Instant, marks: List<Mark>, day: DaySpan, now: Instant): Slot? {
            if (from > now || marks.any { it.kind == kind && from in it.from..it.end(now) }) return null
            val others = marks.filter { it.kind == kind }
            val first = others.map { it.end(now) }.filter { it <= from }.maxOrNull() ?: day.from
            val last = others.map { it.from }.filter { it >= from }.minOrNull() ?: day.to
            val start = maxOf(minOf(from, to).rounded(), first)
            val end = minOf(maxOf(from, to).rounded(), last, now)
            return if (end - start < SlotStep) null else Slot(kind, start, end)
        }

        /** Sans rien dessiner : la dernière heure passée du jour, ou midi un autre jour. Après la saisie voisine, si elle laisse la place. */
        fun suggested(kind: EventKind, marks: List<Mark>, day: DaySpan, now: Instant): Slot {
            val end = if (now < day.to) now.roundedDown() else day.from + 13.hours
            val last = marks.map { it.end(now) }.filter { it <= end - SlotStep }.maxOrNull()
            return Slot(kind, maxOf(end - 1.hours, last ?: (end - 1.hours)), end)
        }
    }
}

private const val HOUR_SECONDS = 3600L

private fun Instant.hourStart(): Instant = Instant.fromEpochSeconds(epochSeconds - epochSeconds.mod(HOUR_SECONDS))

/** À 5 min près. Les fuseaux sont tous décalés de quarts d'heure entiers : l'heure du foyer tombe juste aussi. */
internal fun Instant.rounded(): Instant = (this + SlotStep / 2).roundedDown()

private fun Instant.roundedDown(): Instant = Instant.fromEpochSeconds(epochSeconds - epochSeconds.mod(SlotStep.inWholeSeconds))
