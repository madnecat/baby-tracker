package fr.candelaresi.serelina.ui.event

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.side_left
import fr.candelaresi.serelina.ui.resources.side_left_tile
import fr.candelaresi.serelina.ui.resources.side_right
import fr.candelaresi.serelina.ui.resources.side_right_tile
import fr.candelaresi.serelina.ui.time.Chrono
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.jetbrains.compose.resources.StringResource

// Les détails d'une saisie, lus sans jamais échouer : un champ absent ou inconnu vaut `null`
// (docs/v1/base-de-donnees.md, « Saisies »).

/** Le côté d'une tétée. [code] : la valeur de l'API. [label] : dans une phrase. [tile] : seul, sur sa tuile. */
internal enum class Side(val code: String, val label: StringResource, val tile: StringResource) {
    Left("left", Res.string.side_left, Res.string.side_left_tile),
    Right("right", Res.string.side_right, Res.string.side_right_tile),
    ;

    val other: Side get() = if (this == Left) Right else Left

    companion object {
        fun of(code: String?): Side? = entries.find { it.code == code }
    }
}

internal val EventResponse.kind: EventKind? get() = EventKind.of(type)
internal val EventResponse.start: Instant get() = Instant.parse(startedAt)
internal val EventResponse.end: Instant? get() = endedAt?.let(Instant::parse)

internal val EventResponse.volumeMl: Int? get() = field("volumeMl")?.intOrNull
/** Le code de ce que contient un biberon. */
internal val EventResponse.contents: String? get() = field("contents")?.content
internal val EventResponse.tenthsC: Int? get() = field("tenthsC")?.intOrNull
internal val EventResponse.wet: Boolean get() = field("wet")?.booleanOrNull ?: false
internal val EventResponse.dirty: Boolean get() = field("dirty")?.booleanOrNull ?: false
internal val EventResponse.doseAmount: Double? get() = field("doseAmount")?.doubleOrNull
internal val EventResponse.doseUnit: String? get() = field("doseUnit")?.content

/** Le côté donné en premier. Connu même quand le temps de chaque côté ne l'est pas. */
internal val EventResponse.firstSide: Side? get() = Side.of(field("firstSide")?.content)

/** Les codes de ce qu'on a dit d'une tétée, d'une couche ou d'une contraction. */
internal val EventResponse.quality: String? get() = field("quality")?.content
internal val EventResponse.afterFeed: String? get() = field("afterFeed")?.content
internal val EventResponse.intensity: String? get() = field("intensity")?.content
internal val EventResponse.consistency: String? get() = field("consistency")?.content

internal val EventResponse.location: String? get() = field("location")?.content

/** Le côté en cours, tant que la tétée tourne ou qu'elle est en pause. */
internal val EventResponse.currentSide: Side? get() = Side.of(field("currentSide")?.content)

/** En pause : la tétée tourne encore pour le serveur, mais aucun côté ne compte. Les autres minuteurs n'ont pas de pause. */
internal val EventResponse.paused: Boolean get() = kind == EventKind.Breastfeeding && endedAt == null && sideSince == null

/** Depuis quand elle est en pause. */
internal val EventResponse.pausedSince: Instant?
    get() = (details["pauses"] as? List<*>)?.lastOrNull()?.let { (it as? JsonObject)?.text("from") }?.let(Instant::parse)

/** Le temps donné d'un côté, jusqu'à [now] si c'est celui en cours. */
internal fun EventResponse.timeOn(side: Side, now: Instant): Duration {
    val counted = ((details["sides"] as? JsonObject)?.get(side.code) as? JsonPrimitive)?.longOrNull ?: 0
    val running = sideSince?.takeIf { side == currentSide }?.let { now - it } ?: Duration.ZERO
    return counted.seconds + running.coerceAtLeast(Duration.ZERO)
}

/** Le chrono d'un minuteur : le temps des deux côtés d'une tétée, sans ses pauses ; sinon, depuis le début. */
internal val EventResponse.chrono: Chrono
    get() = if (kind != EventKind.Breastfeeding) Chrono(Duration.ZERO, start) else sideSince.let { since ->
        Chrono(Side.entries.fold(Duration.ZERO) { sum, side -> sum + timeOn(side, since ?: start) }, since)
    }

/** La durée d'une saisie finie. Une tétée ne compte pas ses pauses. */
internal val EventResponse.duration: Duration?
    get() = end?.let { end ->
        Side.entries.fold(Duration.ZERO) { sum, side -> sum + timeOn(side, end) }.takeIf { kind == EventKind.Breastfeeding && it > Duration.ZERO }
            ?: (end - start - pauseTime).coerceAtLeast(Duration.ZERO)
    }

/** Le temps de ses pauses finies, dans ses heures : ce qui en dépasse disparaît quand on les corrige. */
internal val EventResponse.pauseTime: Duration
    get() = (details["pauses"] as? List<*>).orEmpty().filterIsInstance<JsonObject>().fold(Duration.ZERO) { sum, pause ->
        val from = pause.text("from")?.let(Instant::parse)
        val to = pause.text("to")?.let(Instant::parse)
        if (from == null || to == null) sum else sum + (minOf(to, end ?: to) - maxOf(from, start)).coerceAtLeast(Duration.ZERO)
    }

/** Les côtés donnés. Un seul le plus souvent ; aucun pour une ancienne tétée notée sans répartition. */
internal val EventResponse.sidesGiven: List<Side> get() = Side.entries.filter { timeOn(it, end ?: start) > Duration.ZERO }

private val EventResponse.sideSince: Instant? get() = field("sideSince")?.content?.let(Instant::parse)

private fun EventResponse.field(name: String): JsonPrimitive? = details[name].value

private fun JsonObject.text(name: String): String? = get(name).value?.content

/** `null` aussi pour un `null` écrit par le serveur. */
private val JsonElement?.value: JsonPrimitive? get() = (this as? JsonPrimitive)?.takeIf { it !== kotlinx.serialization.json.JsonNull }
