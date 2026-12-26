package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionSeriesDetailResponse
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.contract.ContractionSpreadResponse
import fr.candelaresi.serelina.contract.ContractionWindowResponse
import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.contraction.Contractions
import fr.candelaresi.serelina.ui.contraction.Intensity
import fr.candelaresi.serelina.ui.contraction.start
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Les écarts de la série en cours, en minutes, de la plus ancienne contraction à la plus récente (planche H8.5). */
private val Gaps = listOf(11.0, 10.5, 9.5, 9.0, 8.0, 8.5, 7.5, 7.0, 6.5, 6.0, 6.0, 5.5, 5.5, 5.0, 5.5, 5.0, 5.0)

/** Les contractions des planches H8.1 à H8.6 : rien ne part au serveur, mais le grand bouton et l'intensité marchent. */
internal class SampleContractions(private val clock: HouseholdClock) : Contractions {
    private var ongoing by mutableStateOf(ongoingSeries(clock.now() - 4.minutes))
    private var past = listOf(series("hier", clock.now() - 17.hours, List(6) { 8.0 + 2 * it }), series("lundi", clock.now() - 3.days, listOf(12.0, 13.0, 14.0)))
    private val answers = mutableMapOf<String?, MutableStateFlow<Resource<ContractionsResponse>>>()

    override val chosen: Map<String, Intensity?> = emptyMap()
    override val refused: ApiProblem? = null

    override fun reload() = Unit
    override fun answer(seriesId: String?): StateFlow<Resource<ContractionsResponse>> = answers.getOrPut(seriesId) { MutableStateFlow(Resource(compute(seriesId))) }

    override fun choose(contractionId: String, intensity: Intensity?) = change { list -> list.map { if (it.id == contractionId) it.copy(intensity = intensity?.code) else it } }

    fun start() = change { it + ContractionResponse("contraction-${it.size}", "${clock.now()}", gapSeconds = secondsSince(it.last())) }
    fun stop() = change { it.dropLast(1) + it.last().copy(endedAt = "${clock.now()}", durationSeconds = secondsSince(it.last())) }
    fun cancel() = change { it.dropLast(1) }

    /** Les siennes au Journal. [onChanged] : elles ont changé d'ici. */
    var onChanged: () -> Unit = {}
    fun events(personId: String): List<EventResponse> = (past + listOf(ongoing)).flatten().map { one ->
        val details = one.intensity?.let { JsonObject(mapOf("intensity" to JsonPrimitive(it))) } ?: JsonObject(emptyMap())
        sampleEvent(one.id, personId, EventKind.Contraction.code, one.start, one.endedAt?.let(Instant::parse), details = details)
    }

    /** Corrigée ou effacée ([event] : `null`) au Journal. Les écarts se recomptent. */
    fun edit(id: String, event: EventResponse?) {
        fun List<ContractionResponse>.edited() = mapNotNull { one ->
            if (one.id != id) one
            else event?.let { ContractionResponse(id, it.startedAt, it.endedAt, it.end?.let { end -> (end - it.start).inWholeSeconds }, null, (it.details["intensity"] as? JsonPrimitive)?.content) }
        }.sortedBy { it.start }.let { list -> list.mapIndexed { index, one -> one.copy(gapSeconds = list.getOrNull(index - 1)?.let { (one.start - it.start).inWholeSeconds }) } }
        past = past.map { it.edited() }.filter { it.isNotEmpty() }
        change { it.edited() }
    }

    private fun secondsSince(contraction: ContractionResponse) = (clock.now() - contraction.start).inWholeSeconds

    /** Celle qui tourne, comme un minuteur d'Aujourd'hui. */
    fun running(personId: String): EventResponse? =
        ongoing.last().takeIf { it.endedAt == null }?.let { sampleEvent(it.id, personId, EventKind.Contraction.code, it.start, end = null) }

    fun card() = summary(ongoing).let { ContractionsLastHourCard(window(1.hours), it.startedAt, it.count, it.gaps, ongoing.last()) }

    private fun change(change: (List<ContractionResponse>) -> List<ContractionResponse>) {
        ongoing = change(ongoing)
        answers.forEach { (id, answer) -> answer.value = Resource(compute(id)) }
        onChanged()
    }

    private fun compute(seriesId: String?): ContractionsResponse {
        val all = listOf(ongoing) + past
        val selected = all.find { series -> series.any { it.id == seriesId } } ?: ongoing
        return ContractionsResponse("${clock.now()}", window(1.hours), window(2.hours), ongoing.last(), all.map(::summary), ContractionSeriesDetailResponse(summary(selected), selected))
    }

    private fun window(length: Duration): ContractionWindowResponse {
        val shown = ongoing.filter { it.start > clock.now() - length }
        return ContractionWindowResponse(length.inWholeMinutes.toInt(), shown.size, spread(shown.drop(1).mapNotNull { it.gapSeconds })?.meanSeconds, spread(shown.mapNotNull { it.durationSeconds })?.meanSeconds)
    }

    private fun summary(series: List<ContractionResponse>) = ContractionSeriesResponse(
        series.first().id,
        series.first().startedAt,
        series.last().endedAt,
        ongoing = series === ongoing,
        series.size,
        spread(series.mapNotNull { it.gapSeconds }),
        spread(series.mapNotNull { it.durationSeconds }),
    )

    private fun spread(values: List<Long>) = if (values.isEmpty()) null else ContractionSpreadResponse(values.first(), values.last(), values.min(), values.max(), values.sum() / values.size)
}

private fun ongoingSeries(lastEnd: Instant): List<ContractionResponse> {
    val lengths = List(Gaps.size + 1) { (40 + it * 1.3).toInt() }
    val start = lastEnd - lengths.last().seconds - Gaps.sum().minutes
    // Dites une fois sur deux au début, puis à chaque fois.
    return series("contraction", start, Gaps, lengths).mapIndexed { index, one ->
        one.copy(intensity = (if (index > 12) Intensity.Strong else if (index > 7) Intensity.Moderate else Intensity.Mild).code.takeIf { index > 5 || index % 2 == 0 })
    }
}

private fun series(id: String, start: Instant, gaps: List<Double>, lengths: List<Int> = List(gaps.size + 1) { 45 }): List<ContractionResponse> =
    lengths.mapIndexed { index, length ->
        val from = start + gaps.take(index).sum().minutes
        ContractionResponse("$id-$index", "$from", "${from + length.seconds}", length.toLong(), gaps.getOrNull(index - 1)?.let { (it * 60).toLong() })
    }
