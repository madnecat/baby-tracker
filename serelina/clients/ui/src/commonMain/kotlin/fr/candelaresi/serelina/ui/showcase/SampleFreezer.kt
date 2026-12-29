package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.mutableStateOf
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.FreezerSummary
import fr.candelaresi.serelina.contract.ThawOptionResponse
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.ui.freezer.KEEP_MONTHS
import fr.candelaresi.serelina.ui.freezer.stock.BagChanges
import fr.candelaresi.serelina.ui.freezer.stock.BagDiscard
import fr.candelaresi.serelina.ui.freezer.stock.FreezerReader
import fr.candelaresi.serelina.ui.freezer.stock.FreezerSession
import fr.candelaresi.serelina.ui.freezer.stock.ThawUndo
import fr.candelaresi.serelina.ui.freezer.stock.Thawing
import fr.candelaresi.serelina.ui.freezer.stock.expiry
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Le congélateur des planches H5.9 et H5.21 : le trier, décongeler, jeter et annuler marchent. [since] : aucune poche plus vieille. */
internal class SampleFreezer(private val clock: HouseholdClock, empty: Boolean = false, since: LocalDate? = null) : FreezerReader {
    private val today = clock.today()
    private val flow = MutableStateFlow(Resource(if (empty) stock(emptyList(), emptyList()) else stock(startBags().since(since), startHistory().since(since))))
    override val freezer: StateFlow<Resource<FreezerResponse>> = flow

    /** Le stock du moment, pour Aujourd'hui. */
    val current get() = flow.value.value!!

    override fun retry() = Unit

    override fun plan(targetMl: Int): StateFlow<Resource<ThawPlanResponse>> = MutableStateFlow(Resource(planOf(targetMl)))

    val session = FreezerSession(this, mutableStateOf(emptySet()), Changes(), Discard(), Thaw(), Undo(), Undo())

    /** Une poche de plus, depuis « Congeler une poche ». */
    fun add(bag: FreezerBagResponse) = change(current.bags + bag, current.history)

    private fun change(bags: List<FreezerBagResponse>, history: List<FreezerBagResponse>) {
        flow.value = Resource(stock(bags, history))
    }

    private fun stock(bags: List<FreezerBagResponse>, history: List<FreezerBagResponse>): FreezerResponse {
        val sorted = bags.sortedBy { it.expiresOn }.map { it.copy(daysLeft = today.daysUntil(it.expiry)) }
        val summary = FreezerSummary(sorted.size, sorted.sumOf { it.quantityMl }, sorted.firstOrNull()?.expiresOn, sorted.count { it.daysLeft!! <= 7 })
        return FreezerResponse("$today", summary, sorted, history, ((bags + history).maxOfOrNull { it.reference } ?: 0) + 1, 120)
    }

    private fun bag(reference: Int, ml: Int, daysLeft: Int): FreezerBagResponse {
        val expiry = today.plus(daysLeft, DateTimeUnit.DAY)
        return FreezerBagResponse("$reference", reference, ml, "${expiry.minus(KEEP_MONTHS, DateTimeUnit.MONTH)}", "$expiry", "frozen")
    }

    private fun List<FreezerBagResponse>.since(date: LocalDate?) = filter { date == null || LocalDate.parse(it.frozenOn) >= date }

    private fun startBags() = listOf(bag(3, 100, 0), bag(4, 90, 2), bag(5, 120, 4), bag(8, 110, 61), bag(9, 130, 79), bag(10, 150, 99), bag(12, 120, 119))

    private fun startHistory(): List<FreezerBagResponse> {
        val thawedAt = clock.now() - 12.minutes
        fun ago(days: Int) = (clock.now() - days.days).toString()
        return listOf(
            bag(11, 110, 70).copy(status = "used", statusAt = "$thawedAt", undoableUntil = "${thawedAt + 1.hours}"),
            bag(7, 90, 30).copy(status = "used", statusAt = ago(2)),
            bag(2, 100, 20).copy(status = "discarded", statusAt = ago(3)),
            bag(1, 80, -5).copy(status = "expired"),
            bag(6, 120, -20).copy(status = "discarded"),
            bag(13, 100, 10).copy(status = "used", statusAt = ago(12)),
        )
    }

    /** Les poches une à une, puis par deux : assez pour un exemple, le vrai calcul est au serveur. */
    private fun planOf(targetMl: Int): ThawPlanResponse {
        val bags = current.bags
        fun option(chosen: List<FreezerBagResponse>): ThawOptionResponse {
            val total = chosen.sumOf { it.quantityMl }
            return ThawOptionResponse(chosen, total, total - targetMl, (bags - chosen.toSet()).filter { it.daysLeft!! <= 3 })
        }
        val pairs = bags.flatMapIndexed { index, first -> bags.drop(index + 1).map { listOf(first, it) } }
        val options = (bags.map { listOf(it) } + pairs).map(::option).filter { it.overshootMl >= 0 }
            .sortedWith(compareBy({ it.leavesUrgent.size }, { it.overshootMl })).take(3)
        return if (options.isEmpty()) ThawPlanResponse(targetMl, false, listOf(option(bags)).filter { bags.isNotEmpty() }) else ThawPlanResponse(targetMl, true, options)
    }

    private inner class Changes : SampleSending<Unit>(), BagChanges {
        override val reference: Int? = null

        override fun save(bagId: String, bag: UpdateFreezerBagRequest) {
            change(current.bags.map { if (it.id == bagId) it.with(bag) else it }, current.history)
            done = Unit
        }
    }

    private fun FreezerBagResponse.with(bag: UpdateFreezerBagRequest) = copy(
        reference = bag.reference ?: reference,
        quantityMl = bag.quantityMl ?: quantityMl,
        frozenOn = bag.frozenOn ?: frozenOn,
        expiresOn = bag.expiresOn ?: expiresOn,
        notes = (bag.notes ?: notes)?.ifEmpty { null },
    )

    /** Les poches [ids] passent dans l'historique. */
    private fun takeOut(ids: List<String>, change: (FreezerBagResponse) -> FreezerBagResponse): List<FreezerBagResponse> {
        val (out, left) = current.bags.partition { it.id in ids }
        val moved = out.map(change)
        change(left, moved + current.history)
        return moved
    }

    private inner class Discard : SampleSending<Unit>(), BagDiscard {
        override fun discard(bagId: String) {
            takeOut(listOf(bagId)) { it.copy(status = "discarded", statusAt = "${clock.now()}") }
            done = Unit
        }
    }

    private inner class Thaw : SampleSending<List<FreezerBagResponse>>(), Thawing {
        override fun thaw(bagIds: List<String>, form: Panel) {
            done = takeOut(bagIds) { it.copy(status = "used", statusAt = "${clock.now()}", undoableUntil = "${clock.now() + 1.hours}") }
        }
    }

    private inner class Undo : SampleSending<Unit>(), ThawUndo {
        override fun undo(bagIds: List<String>) {
            val (back, left) = current.history.partition { it.id in bagIds }
            change(current.bags + back.map { it.copy(status = "frozen", statusAt = null, undoableUntil = null) }, left)
            done = Unit
        }
    }
}
