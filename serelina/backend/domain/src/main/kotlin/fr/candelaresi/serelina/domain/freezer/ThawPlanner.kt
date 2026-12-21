package fr.candelaresi.serelina.domain.freezer

import java.time.LocalDate

/** Une façon de faire le biberon : les poches à décongeler, leur total, ce qui dépasse, et les poches urgentes laissées. */
data class ThawOption(
    val bags: List<FreezerBag>,
    val totalMl: Int,
    /** Le lait en trop, en ml ; négatif quand le stock ne suffit pas (ce qui manque). */
    val overshootMl: Int,
    /** Les poches qui périment dans [ThawPlanner.URGENT_DAYS] jours et que ce choix laisse : elles risquent d'être perdues. */
    val leavesUrgent: List<FreezerBag>,
)

/**
 * « Décongeler du lait » (H5.11) : jusqu'à trois options, la suggérée en premier. [enough] faux : le stock
 * n'atteint pas [targetMl], la seule option est alors toutes les poches (aucune s'il n'y en a pas).
 */
data class ThawPlan(val targetMl: Int, val enough: Boolean, val options: List<ThawOption>)

/**
 * Quelles poches décongeler pour un biberon (B-110), porté tel quel de la 0.20 (`freezerPlanner.js`) : ses tests
 * servent de spécification. Une poche décongelée ne retourne pas au congélateur, on choisit donc des poches
 * **entières** et la cible est un minimum : un peu de lait en trop vaut mieux qu'une poche perdue à sa date.
 *
 * Coût d'un choix S (le plus bas gagne ; tout en entiers, pour des égalités exactes et des résultats stables) :
 * `dépassement(total - cible) + poches de S + fraîcheur des poches de S - gâchis évité des poches PAS dans S`.
 * Le gâchis est ce qui fait répondre « les trois » à « 50 ml + 30 ml qui périment demain, 60 ml frais, 110 ml
 * voulus » (140 ml), plutôt que 50 + 60 en laissant périr les 30 ml.
 *
 * Fonction pure : ni base, ni horloge (le jour est donné). Les poches reçues sont celles encore au congélateur.
 */
object ThawPlanner {
    /** Une poche qui périme dans ce nombre de jours est « urgente » : la laisser coûte très cher. */
    const val URGENT_DAYS = 3

    /** Une poche qui périme dans ce nombre de jours « périme bientôt » : la laisser coûte un peu. */
    const val SOON_DAYS = 7

    /** Le plus gros biberon qu'on peut demander, en ml. */
    const val MAX_TARGET_ML = 2_000

    private const val MAX_OPTIONS = 3

    // Décongeler du lait que personne ne boira le gâche autant que le laisser périr : sauver une poche urgente
    // ne paie que tant que le lait en trop reste plausible à utiliser (au-delà de LARGE_OVERSHOOT_ML, le
    // dépassement coûte plus qu'il ne sauve).
    internal const val OVERSHOOT_PER_ML = 30
    internal const val LARGE_OVERSHOOT_ML = 60
    internal const val LARGE_OVERSHOOT_EXTRA_PER_ML = 150
    internal const val PER_BAG = 800
    internal const val FRESHNESS_PER_DAY = 5
    internal const val FRESHNESS_DAYS_CAP = 130
    internal const val URGENT_WASTE_PER_ML = 80
    internal const val SOON_WASTE_PER_ML = 25

    /** [targetMl] doit être entre 1 et [MAX_TARGET_ML] (vérifié par l'appelant). */
    fun plan(bagsInFreezer: List<FreezerBag>, targetMl: Int, today: LocalDate): ThawPlan {
        require(targetMl in 1..MAX_TARGET_ML) { "targetMl out of range" }
        // Triées par numéro puis identifiant : deux choix de même coût se départagent toujours pareil.
        val items = bagsInFreezer.filter { it.isInFreezer(today) }
            .sortedWith(compareBy({ it.reference }, { it.id.toString() }))
            .map { Item(it, it.daysLeft(today)) }

        val first = bestSet(items, targetMl, banned = null)
            ?: return ThawPlan(targetMl, enough = false, options = if (items.isEmpty()) emptyList() else listOf(describe(Choice(items, items.sumOf { it.ml }, 0), items, targetMl)))

        // Les autres options : pour chaque poche de la suggestion, le meilleur choix qui s'en passe.
        val seen = mutableSetOf(first.key())
        val alternatives = first.items.mapNotNull { bestSet(items, targetMl, banned = it) }
            .filter { seen.add(it.key()) }
            .sortedWith(compareBy({ it.cost }, { it.key() }))
            .take(MAX_OPTIONS - 1)
        return ThawPlan(targetMl, enough = true, options = (listOf(first) + alternatives).map { describe(it, items, targetMl) })
    }

    private class Item(val bag: FreezerBag, val daysLeft: Int) {
        val ml get() = bag.quantityMl
    }

    private class Choice(val items: List<Item>, val totalMl: Int, val cost: Int) {
        fun key(): String = items.joinToString(",") { it.bag.id.toString() }
    }

    private fun overshootCost(over: Int): Int =
        OVERSHOOT_PER_ML * over + LARGE_OVERSHOOT_EXTRA_PER_ML * maxOf(0, over - LARGE_OVERSHOOT_ML)

    private fun wastePerMl(daysLeft: Int): Int = when {
        daysLeft <= URGENT_DAYS -> URGENT_WASTE_PER_ML
        daysLeft <= SOON_DAYS -> SOON_WASTE_PER_ML
        else -> 0
    }

    /**
     * Le meilleur ensemble de poches pour [targetMl], sans [banned]. Exact : un sac à dos 0/1 sur le total en ml
     * (le coût dépend du total plus d'une somme sur les poches choisies, rien à énumérer). `null` si la cible
     * est hors d'atteinte.
     */
    private fun bestSet(all: List<Item>, targetMl: Int, banned: Item?): Choice? {
        val usable = all.filter { it !== banned }
        val sum = usable.sumOf { it.ml }
        if (sum < targetMl) return null
        // Aucun total au-delà de [cap] ne peut gagner : retirer n'importe quelle poche (500 ml au plus) d'un tel
        // choix garde la cible atteinte et baisse toujours le coût (le dépassement coûte 180 par ml au-delà de
        // 60 ml, plus que le gâchis évité, 80 par ml au plus). La table reste donc petite, quel que soit le stock.
        val cap = minOf(sum, targetMl + LARGE_OVERSHOOT_ML + Freezer.MAX_BAG_ML)

        // best[t] : coût minimal d'un ensemble de total t ; took[i][t] : la poche i a produit ce minimum.
        val best = LongArray(cap + 1) { Long.MAX_VALUE }.also { it[0] = 0 }
        val took = Array(usable.size) { BooleanArray(cap + 1) }
        var reachable = 0
        usable.forEachIndexed { i, item ->
            // Ce que la poche ajoute, net du gâchis qu'elle évite (peut être négatif).
            val bagCost = PER_BAG + FRESHNESS_PER_DAY * minOf(item.daysLeft, FRESHNESS_DAYS_CAP) - wastePerMl(item.daysLeft) * item.ml
            for (t in minOf(reachable, cap) downTo 0) {
                if (best[t] == Long.MAX_VALUE) continue
                val next = t + item.ml
                if (next > cap) continue
                val cost = best[t] + bagCost
                if (cost < best[next]) {
                    best[next] = cost
                    took[i][next] = true
                }
            }
            reachable += item.ml
        }

        var bestTotal = -1
        var bestCost = Long.MAX_VALUE
        for (t in targetMl..cap) {
            if (best[t] == Long.MAX_VALUE) continue
            val cost = best[t] + overshootCost(t - targetMl)
            if (cost < bestCost) {
                bestCost = cost
                bestTotal = t
            }
        }
        if (bestTotal < 0) return null

        // Remonter la table : took[i][t] note la DERNIÈRE écriture de best[t], celle qui a été gardée.
        val chosen = ArrayList<Item>()
        var t = bestTotal
        for (i in usable.indices.reversed()) {
            if (took[i][t]) {
                chosen.add(usable[i])
                t -= usable[i].ml
            }
        }
        return Choice(chosen.reversed(), bestTotal, bestCost.toInt())
    }

    private fun describe(choice: Choice, items: List<Item>, targetMl: Int): ThawOption {
        val chosen = choice.items.toSet()
        return ThawOption(
            bags = choice.items.map { it.bag },
            totalMl = choice.totalMl,
            overshootMl = choice.totalMl - targetMl,
            leavesUrgent = items.filter { it !in chosen && it.daysLeft <= URGENT_DAYS }.map { it.bag },
        )
    }
}
