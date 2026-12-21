package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Le congélateur d'un foyer (B-110 ; api.md « Congélateur », design/decisions.md « Congélateur ») : l'objet
 * métier de la carte (DDD léger). Repris de la 0.20 (`freezerService.js`) sans rien ajouter :
 * - des poches numérotées (le numéro s'écrit sur la poche) : le suivant est le plus grand jamais donné plus un ;
 *   un numéro tapé à la main ne dépasse pas le plus grand de plus de [MAX_REFERENCE_JUMP] (une faute de frappe
 *   comme 5000 pousserait tous les suivants), et n'est pas celui d'une poche encore congelée ;
 * - une date limite proposée à 4 mois ([SHELF_LIFE_MONTHS]), modifiable, jamais déjà passée quand on la choisit ;
 * - de 1 à [MAX_BAG_ML] ml, une note facultative ;
 * - modifier, jeter, décongeler une poche **encore au congélateur** ; décongeler est tout ou rien (une suggestion
 *   devenue fausse, parce que l'autre parent vient de décongeler une poche, n'est jamais appliquée à moitié) ;
 * - annuler une décongélation pendant [UNDO_WINDOW] (une erreur de clic, pas recongeler du lait).
 *
 * « Périmée » se calcule à la lecture : rien ne s'écrit quand la date passe (pas de tâche planifiée en v1.0).
 * L'objet est immuable : chaque action rend les poches changées, que le service enregistre. Ni base ni HTTP ici.
 * [bags] : toutes les poches du foyer ; [now] et [timezone] donnent le jour du foyer.
 */
class Freezer(val bags: List<FreezerBag>, timezone: HouseholdTimezone, private val now: Instant) {
    private val zone = timezone
    val today: LocalDate = timezone.today(now)

    /** Les poches encore au congélateur, de celle qui périme la première à la dernière. */
    fun inFreezer(): List<FreezerBag> =
        bags.filter { it.isInFreezer(today) }.sortedWith(compareBy({ it.expiresOn }, { it.reference }))

    /** Les poches qui périment dans [ThawPlanner.SOON_DAYS] jours : la carte « poches qui périment » d'Aujourd'hui (B-112). */
    fun expiringSoon(): List<FreezerBag> = inFreezer().filter { it.daysLeft(today) <= ThawPlanner.SOON_DAYS }

    /** L'historique (utilisées, périmées, jetées), la plus récente d'abord, [limit] au plus. */
    fun history(limit: Int = HISTORY_LIMIT): List<FreezerBag> =
        bags.filter { !it.isInFreezer(today) }
            .sortedWith(compareByDescending<FreezerBag> { closedAt(it) }.thenByDescending { it.reference })
            .take(limit)

    /** Quand la poche a quitté le congélateur : décongelée ou jetée à [FreezerBag.statusAt], périmée au lendemain de sa date. */
    fun closedAt(bag: FreezerBag): Instant = bag.statusAt ?: zone.startOfDayAfter(bag.expiresOn)

    /** Le numéro de la prochaine poche : un de plus que le plus grand jamais donné (un numéro ne revient pas de lui-même). */
    fun nextReference(): Int = (bags.maxOfOrNull { it.reference } ?: 0) + 1

    /** Jusqu'à quand la décongélation de [bag] peut être annulée ; `null` si elle ne peut pas (ou plus) l'être. */
    fun undoableUntil(bag: FreezerBag): Instant? {
        val thawedAt = bag.statusAt ?: return null
        val until = thawedAt.plus(UNDO_WINDOW)
        return until.takeIf { bag.status == BagStatus.USED && it > now && !bag.expiresOn.isBefore(today) }
    }

    /** Congeler une poche (H2.20, H2.21). */
    fun freeze(id: FreezerBagId, form: NewBagForm): FreezerOutcome<FreezerBag> = checked {
        val frozenOn = form.frozenOn ?: today
        if (frozenOn.isAfter(today)) invalid("frozenOn", "Freezing date is in the future")
        val expiresOn = form.expiresOn ?: frozenOn.plusMonths(SHELF_LIFE_MONTHS)
        checkDates(frozenOn, expiresOn, expiryChosen = true)
        FreezerBag(
            id = id,
            reference = form.reference?.let { checkedReference(it, self = null) } ?: nextReference(),
            quantityMl = checkedQuantity(form.quantityMl),
            frozenOn = frozenOn,
            expiresOn = expiresOn,
            status = BagStatus.FROZEN,
            statusAt = null,
            notes = cleanNotes(form.notes),
        )
    }

    /** Modifier une poche encore au congélateur (H5.10) : ce qui est déjà sorti est de l'historique. */
    fun edit(id: FreezerBagId, changes: BagChanges): FreezerOutcome<FreezerBag> = checked {
        val bag = inFreezerBag(id, "Only bags in the freezer can be edited")
        val frozenOn = changes.frozenOn ?: bag.frozenOn
        if (changes.frozenOn != null && frozenOn.isAfter(today)) invalid("frozenOn", "Freezing date is in the future")
        // Changer le jour de congélation déplace la date limite avec lui, sauf si une date limite est donnée.
        val expiresOn = changes.expiresOn ?: if (changes.frozenOn != null) frozenOn.plusMonths(SHELF_LIFE_MONTHS) else bag.expiresOn
        checkDates(frozenOn, expiresOn, expiryChosen = expiresOn != bag.expiresOn)
        bag.copy(
            reference = changes.reference?.takeIf { it != bag.reference }?.let { checkedReference(it, self = bag.id) } ?: bag.reference,
            quantityMl = changes.quantityMl?.let(::checkedQuantity) ?: bag.quantityMl,
            frozenOn = frozenOn,
            expiresOn = expiresOn,
            notes = if (changes.notes == null) bag.notes else cleanNotes(changes.notes),
        )
    }

    /** Jeter une poche (H5.10, avec confirmation côté app) : elle passe dans l'historique comme « jetée ». */
    fun discard(id: FreezerBagId): FreezerOutcome<FreezerBag> = checked {
        inFreezerBag(id, "Only bags in the freezer can be thrown away").copy(status = BagStatus.DISCARDED, statusAt = now)
    }

    /** Quelles poches décongeler pour [targetMl] (H5.11) : lecture seule, rien ne change avant [thaw]. */
    fun plan(targetMl: Int): FreezerOutcome<ThawPlan> = checked {
        if (targetMl !in 1..ThawPlanner.MAX_TARGET_ML) invalid("targetMl", "targetMl must be between 1 and ${ThawPlanner.MAX_TARGET_ML}")
        ThawPlanner.plan(inFreezer(), targetMl, today)
    }

    /** Décongeler ces poches (elles passent « utilisées »), tout ou rien. */
    fun thaw(ids: List<FreezerBagId>): FreezerOutcome<List<FreezerBag>> = checked {
        checkIds(ids)
        ids.map { inFreezerBag(it, "Some of these bags are no longer in the freezer") }
            .map { it.copy(status = BagStatus.USED, statusAt = now) }
    }

    /**
     * Annuler une décongélation (H5.12), tout ou rien : chaque poche doit avoir été décongelée il y a moins de
     * [UNDO_WINDOW], et sa date limite ne doit pas être passée. Son numéro ne doit pas avoir été repris entre-temps.
     */
    fun unthaw(ids: List<FreezerBagId>): FreezerOutcome<List<FreezerBag>> = checked {
        checkIds(ids)
        val back = ids.map { id ->
            val bag = bag(id)
            if (undoableUntil(bag) == null) refuse(FreezerProblem.UNDO_UNAVAILABLE, null, "This thaw can no longer be undone")
            bag.copy(status = BagStatus.FROZEN, statusAt = null)
        }
        val taken = bags.filter { it.status == BagStatus.FROZEN }.map { it.reference }
        val references = taken + back.map { it.reference }
        if (references.size != references.toSet().size) {
            refuse(FreezerProblem.REFERENCE_TAKEN, "reference", "Another bag in the freezer now has this number")
        }
        back
    }

    private fun bag(id: FreezerBagId): FreezerBag =
        bags.firstOrNull { it.id == id } ?: refuse(FreezerProblem.UNKNOWN_BAG, null, "Freezer bag not found")

    private fun inFreezerBag(id: FreezerBagId, message: String): FreezerBag =
        bag(id).takeIf { it.isInFreezer(today) } ?: refuse(FreezerProblem.NOT_FROZEN, null, message)

    private fun checkIds(ids: List<FreezerBagId>) {
        if (ids.isEmpty() || ids.size > MAX_BAGS_AT_ONCE) invalid("bagIds", "bagIds must list between 1 and $MAX_BAGS_AT_ONCE bags")
        if (ids.toSet().size != ids.size) invalid("bagIds", "bagIds must be distinct")
    }

    private fun checkedQuantity(quantityMl: Int): Int =
        quantityMl.takeIf { it in 1..MAX_BAG_ML } ?: invalid("quantityMl", "quantityMl must be between 1 and $MAX_BAG_ML")

    private fun checkedReference(reference: Int, self: FreezerBagId?): Int {
        if (reference !in 1..MAX_REFERENCE) invalid("reference", "reference must be a positive whole number")
        val highest = bags.filter { it.id != self }.maxOfOrNull { it.reference } ?: 0
        if (reference > highest + MAX_REFERENCE_JUMP) {
            invalid("reference", "reference cannot be more than $MAX_REFERENCE_JUMP above the highest number")
        }
        if (bags.any { it.id != self && it.status == BagStatus.FROZEN && it.reference == reference }) {
            refuse(FreezerProblem.REFERENCE_TAKEN, "reference", "Another bag in the freezer already has this number")
        }
        return reference
    }

    private fun checkDates(frozenOn: LocalDate, expiresOn: LocalDate, expiryChosen: Boolean) {
        if (expiresOn.isBefore(frozenOn)) invalid("expiresOn", "expiresOn cannot be before frozenOn")
        if (expiryChosen && expiresOn.isBefore(today)) invalid("expiresOn", "expiresOn is already in the past")
    }

    companion object {
        /** La date limite proposée : 4 mois après la congélation (31 oct. + 4 mois = 28 ou 29 févr.). */
        const val SHELF_LIFE_MONTHS = 4L
        const val MAX_BAG_ML = 500
        const val MAX_REFERENCE = 1_000_000
        const val MAX_REFERENCE_JUMP = 10
        const val MAX_BAGS_AT_ONCE = 50
        const val NOTES_MAX = 200
        const val HISTORY_LIMIT = 30

        /** Le temps pour annuler une décongélation (erreur de clic). */
        val UNDO_WINDOW: Duration = Duration.ofHours(1)

        /** La note nettoyée (comme une mesure de croissance) ; vide : pas de note. Texte libre, donnée de santé. */
        internal fun cleanNotes(raw: String?): String? {
            val notes = raw?.replace("\r\n", "\n")?.replace('\t', ' ')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            if (notes.codePointCount(0, notes.length) > NOTES_MAX) invalid("notes", "Notes are too long")
            if (notes.any { it.isISOControl() && it != '\n' }) invalid("notes", "Notes contain a control character")
            return notes
        }
    }
}
