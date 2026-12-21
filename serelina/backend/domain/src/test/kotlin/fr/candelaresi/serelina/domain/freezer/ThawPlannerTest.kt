package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.FreezerBagId
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

// Les tests de `freezerPlanner.test.js` (0.20), portés : ils servent de spécification au planificateur.

private val TODAY: LocalDate = LocalDate.parse("2026-10-25")

/** Une poche n° [ref] de [ml] ml qui périme dans [days] jours (négatif : déjà passée). */
internal fun bag(ref: Int, ml: Int, days: Long, status: BagStatus = BagStatus.FROZEN) = FreezerBag(
    id = FreezerBagId(UUID(0, ref.toLong())),
    reference = ref,
    quantityMl = ml,
    frozenOn = TODAY.minusDays(10),
    expiresOn = TODAY.plusDays(days),
    status = status,
    statusAt = null,
    notes = null,
)

private fun ThawOption.refs() = bags.map { it.reference }.sorted()

class ThawPlannerTest {
    private fun plan(bags: List<FreezerBag>, target: Int) = ThawPlanner.plan(bags, target, TODAY)

    @Test
    fun `l'exemple - 50 et 30 qui perimment demain, 60 frais, 110 voulus - les trois poches`() {
        val p = plan(listOf(bag(1, 50, 1), bag(2, 30, 1), bag(3, 60, 100)), 110)
        assertTrue(p.enough)
        assertEquals(listOf(1, 2, 3), p.options[0].refs())
        assertEquals(140 to 30, p.options[0].totalMl to p.options[0].overshootMl)
        assertEquals(emptyList(), p.options[0].leavesUrgent)
    }

    @Test
    fun `sans urgence, le total exact gagne`() {
        val p = plan(listOf(bag(1, 50, 60), bag(2, 60, 60), bag(3, 30, 60)), 110)
        assertEquals(listOf(1, 2), p.options[0].refs())
        assertEquals(0, p.options[0].overshootMl)
    }

    @Test
    fun `a total egal, la plus ancienne puis le moins de poches`() {
        assertEquals(listOf(1), plan(listOf(bag(2, 50, 90), bag(1, 50, 20)), 50).options[0].refs())
        assertEquals(listOf(1), plan(listOf(bag(1, 100, 60), bag(2, 50, 60), bag(3, 50, 60)), 100).options[0].refs())
    }

    @Test
    fun `une poche urgente sert meme si elle depasse, et les urgentes laissees sont signalees`() {
        val p = plan(listOf(bag(1, 120, 1), bag(2, 60, 90)), 60)
        assertEquals(listOf(1), p.options[0].refs())
        assertEquals(60, p.options[0].overshootMl)
        val three = plan(listOf(bag(1, 100, 1), bag(2, 100, 2), bag(3, 100, 3)), 100)
        assertEquals(1, three.options[0].bags.size)
        assertEquals(2, three.options[0].leavesUrgent.size)
        assertEquals(listOf(2), plan(listOf(bag(1, 100, 3), bag(2, 100, 1)), 100).options[0].refs())
    }

    @Test
    fun `une poche qui perime aujourd'hui est proposee, pas celle d'hier`() {
        assertEquals(listOf(1), plan(listOf(bag(1, 50, 0), bag(2, 50, -1)), 50).options[0].refs())
    }

    @Test
    fun `stock insuffisant - une option avec tout, enough faux - et stock vide`() {
        val p = plan(listOf(bag(1, 30, 10), bag(2, 40, 10)), 200)
        assertEquals(false, p.enough)
        assertEquals(listOf(1, 2), p.options.single().refs())
        assertEquals(70 to -130, p.options[0].totalMl to p.options[0].overshootMl)
        assertEquals(emptyList(), plan(emptyList(), 100).options)
        assertEquals(emptyList(), plan(listOf(bag(1, 50, -5)), 50).options)
    }

    @Test
    fun `une cible hors plage est refusee`() {
        for (bad in listOf(0, -10, 2_001)) assertFailsWith<IllegalArgumentException> { plan(listOf(bag(1, 50, 10)), bad) }
    }

    @Test
    fun `les autres options utilisent d'autres poches et ne se repetent pas`() {
        val p = plan(listOf(bag(1, 50, 40), bag(2, 50, 41), bag(3, 50, 42), bag(4, 60, 43), bag(5, 30, 44)), 110)
        assertTrue(p.options.size in 2..3)
        assertEquals(p.options.size, p.options.map { it.refs() }.toSet().size)
        p.options.forEach { assertTrue(it.totalMl >= 110) }
    }

    @Test
    fun `des poches identiques donnent toujours le meme choix`() {
        val stock = listOf(bag(3, 50, 30), bag(1, 50, 30), bag(2, 50, 30))
        assertEquals(plan(stock, 50).options[0].refs(), plan(stock.reversed(), 50).options[0].refs())
    }

    @Test
    fun `meme cout optimal qu'une recherche exhaustive, sur 300 stocks au hasard`() {
        val rand = Random(42)
        repeat(300) { round ->
            val stock = List(1 + rand.nextInt(9)) { i -> bag(i + 1, 10 * (1 + rand.nextInt(12)), rand.nextLong(-3, 127)) }
            val target = 10 * (1 + rand.nextInt(15))
            val expected = bruteForceCost(stock, target)
            val p = plan(stock, target)
            if (expected == null) {
                assertEquals(false, p.enough, "tour $round")
                return@repeat
            }
            assertTrue(p.enough, "tour $round")
            val chosen = p.options[0].bags.map { it.id }.toSet()
            assertEquals(expected, cost(stock, chosen, target), "tour $round")
        }
    }

    @Test
    fun `invariants sur des stocks au hasard`() {
        val rand = Random(7)
        repeat(200) {
            val stock = List(rand.nextInt(14)) { i -> bag(i + 1, 5 * (1 + rand.nextInt(40)), rand.nextLong(-10, 130)) }
            val target = 5 * (1 + rand.nextInt(50))
            val p = plan(stock, target)
            for (o in p.options) {
                assertEquals(o.bags.size, o.bags.toSet().size)
                assertEquals(o.totalMl, o.bags.sumOf { it.quantityMl })
                assertEquals(o.overshootMl, o.totalMl - target)
                o.bags.forEach { assertTrue(it.daysLeft(TODAY) >= 0) }
                if (p.enough) assertTrue(o.totalMl >= target)
            }
            assertEquals(p.options.size, p.options.map { it.refs() }.toSet().size)
        }
    }

    @Test
    fun `un gros stock (150 poches) se planifie`() {
        val rand = Random(99)
        val stock = List(150) { i -> bag(i + 1, 20 + rand.nextInt(15) * 10, rand.nextLong(0, 120)) }
        assertTrue(plan(stock, 120).enough)
    }

    // Le même modèle de coût, écrit à part et naïvement (toutes les combinaisons).
    private fun cost(stock: List<FreezerBag>, chosen: Set<FreezerBagId>, target: Int): Long {
        var total = 0
        var cost = 0L
        for (b in stock) {
            val d = b.daysLeft(TODAY)
            if (d < 0) continue
            if (b.id in chosen) {
                total += b.quantityMl
                cost += ThawPlanner.PER_BAG + ThawPlanner.FRESHNESS_PER_DAY * minOf(d, ThawPlanner.FRESHNESS_DAYS_CAP)
            } else {
                val waste = when {
                    d <= ThawPlanner.URGENT_DAYS -> ThawPlanner.URGENT_WASTE_PER_ML
                    d <= ThawPlanner.SOON_DAYS -> ThawPlanner.SOON_WASTE_PER_ML
                    else -> 0
                }
                cost += waste * b.quantityMl
            }
        }
        val over = total - target
        return cost + ThawPlanner.OVERSHOOT_PER_ML * over + ThawPlanner.LARGE_OVERSHOOT_EXTRA_PER_ML * maxOf(0, over - ThawPlanner.LARGE_OVERSHOOT_ML)
    }

    private fun bruteForceCost(stock: List<FreezerBag>, target: Int): Long? {
        val items = stock.filter { it.daysLeft(TODAY) >= 0 }
        var best: Long? = null
        for (mask in 1 until (1 shl items.size)) {
            val chosen = items.filterIndexed { i, _ -> (mask shr i) and 1 == 1 }
            if (chosen.sumOf { it.quantityMl } < target) continue
            val c = cost(stock, chosen.map { it.id }.toSet(), target)
            if (best == null || c < best) best = c
        }
        return best
    }
}
