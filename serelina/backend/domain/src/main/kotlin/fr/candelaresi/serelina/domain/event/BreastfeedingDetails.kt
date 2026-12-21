package fr.candelaresi.serelina.domain.event

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.time.Instant

enum class Side(override val code: String) : DetailCode {
    LEFT("left"),
    RIGHT("right"),
    ;

    fun other(): Side = if (this == LEFT) RIGHT else LEFT
}

/** « Comment ça s'est passé ? » (H2.6) : une pastille au plus. Valeurs de la 0.20 (`feed.tag`). */
enum class FeedQuality(override val code: String) : DetailCode {
    EFFICIENT("efficient"),
    SEARCHING("searching"),
    DOZED("dozed"),
    HARD_LATCH("hard_latch"),
}

/** « Après » (H2.6) : rassasiée ou encore faim. Valeurs de la 0.20 (`feed.after`). */
enum class AfterFeed(override val code: String) : DetailCode { SATISFIED("satisfied"), STILL_HUNGRY("still_hungry") }

/** Le temps passé de chaque côté, en secondes, pauses exclues. */
data class SideTimes(val leftSeconds: Int, val rightSeconds: Int) {
    val totalSeconds: Long get() = leftSeconds.toLong() + rightSeconds

    fun plus(side: Side, seconds: Long): SideTimes {
        val add = seconds.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        return if (side == Side.LEFT) copy(leftSeconds = leftSeconds + add) else copy(rightSeconds = rightSeconds + add)
    }

    companion object {
        val ZERO = SideTimes(0, 0)

        /** Un jour au plus de chaque côté : au-delà, c'est une erreur. */
        val SECONDS = 0..86_400
    }
}

/** Une pause du minuteur ; [to] vide tant qu'elle dure. */
data class Pause(val from: Instant, val to: Instant?)

/**
 * Le `details` d'une tétée (base-de-donnees.md) : premier côté, temps de chaque côté, pauses, qualité et
 * « après » (facultatifs, à l'arrêt, H2.6).
 *
 * Pendant le minuteur, il garde aussi son état, écrit seulement par [Timer] et lu par les apps pour afficher
 * le chrono : [currentSide] (le côté en cours) et [sideSince] (depuis quand ce côté compte ; vide en pause).
 * Les deux sont vides une fois la tétée arrêtée. [sides] est vide pour une tétée notée après coup sans
 * répartition (comme « les deux » de la 0.20).
 */
data class BreastfeedingDetails(
    val firstSide: Side?,
    val sides: SideTimes?,
    val pauses: List<Pause>,
    val quality: FeedQuality?,
    val afterFeed: AfterFeed?,
    val currentSide: Side?,
    val sideSince: Instant?,
) : EventDetails {
    val isPaused: Boolean get() = pauses.isNotEmpty() && pauses.last().to == null

    override fun toJson() = buildJsonObject {
        putCode("firstSide", firstSide)
        sides?.let { putJsonObject("sides") { put("left", it.leftSeconds); put("right", it.rightSeconds) } }
        if (pauses.isNotEmpty()) {
            put(
                "pauses",
                buildJsonArray {
                    pauses.forEach { p -> add(buildJsonObject { put("from", p.from.toString()); p.to?.let { put("to", it.toString()) } }) }
                },
            )
        }
        putCode("quality", quality)
        putCode("afterFeed", afterFeed)
        putCode("currentSide", currentSide)
        sideSince?.let { put("sideSince", it.toString()) }
    }

    companion object {
        /** Ce que le client envoie ; le reste est l'état du minuteur. */
        val CLIENT_KEYS = setOf("firstSide", "sides", "quality", "afterFeed")
        private val ALL_KEYS = CLIENT_KEYS + setOf("pauses", "currentSide", "sideSince")

        /** Assez pour une longue tétée hachée, en restant loin des 4 Ko de `details`. */
        const val MAX_PAUSES = 20

        internal fun read(r: DetailsReader): BreastfeedingDetails {
            r.allowOnly(ALL_KEYS)
            val sides = r.obj("sides")?.let { s ->
                s.allowOnly(setOf("left", "right"))
                SideTimes(s.int("left", SideTimes.SECONDS) ?: 0, s.int("right", SideTimes.SECONDS) ?: 0)
            }
            val pauses = r.list("pauses", MAX_PAUSES).map { p ->
                p.allowOnly(setOf("from", "to"))
                Pause(p.instant("from") ?: p.refuse("from", "Pause start is required"), p.instant("to"))
            }
            return BreastfeedingDetails(
                firstSide = r.code("firstSide", Side.entries),
                sides = sides,
                pauses = pauses,
                quality = r.code("quality", FeedQuality.entries),
                afterFeed = r.code("afterFeed", AfterFeed.entries),
                currentSide = r.code("currentSide", Side.entries),
                sideSince = r.instant("sideSince"),
            )
        }
    }
}
