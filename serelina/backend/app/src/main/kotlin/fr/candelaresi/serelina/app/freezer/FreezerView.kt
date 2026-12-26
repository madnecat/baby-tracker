package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.FreezerSummary
import fr.candelaresi.serelina.contract.ThawOptionResponse
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.freezer.Freezer
import fr.candelaresi.serelina.domain.freezer.FreezerBag
import fr.candelaresi.serelina.domain.freezer.FreezerRights
import fr.candelaresi.serelina.domain.freezer.ThawPlan
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.persistence.household.FreezerBagRow
import java.time.Instant

// Le congélateur dans le format de l'API (B-110, H5.9 à H5.12) : toute la vue en une réponse, et les poches
// telles que l'app les affiche. Les calculs (périmée, jours restants, annulation possible) viennent de `Freezer`.

/**
 * Ce qu'il faut pour écrire une poche : l'objet métier (le jour, l'annulation), et qui a congelé et décongelé chaque poche.
 * [canUndoThawBy] : celui qui lit peut-il annuler la décongélation faite par ce compte ? Voir [FreezerRights.canUndoThaw].
 */
internal class FreezerSnapshot(
    rows: List<FreezerBagRow>,
    timezone: HouseholdTimezone,
    now: Instant,
    private val canUndoThawBy: (AccountId?) -> Boolean = { true },
) {
    val freezer = Freezer(rows.map { it.bag }, timezone, now)

    private val enteredBy: Map<FreezerBagId, AccountId?> = rows.associate { it.bag.id to it.enteredBy }

    /** Qui a sorti chaque poche du congélateur, pour les droits de [FreezerRights]. */
    val thawedBy: Map<FreezerBagId, AccountId?> = rows.associate { it.bag.id to it.statusBy }

    /** La dernière poche congelée (pour pré-remplir sa quantité) ; à la même heure, le plus grand numéro. */
    val lastFrozen: FreezerBag? = rows.maxWithOrNull(compareBy({ it.createdAt }, { it.bag.reference }))?.bag

    /** L'aidant [caregiver] a quelque chose à faire au congélateur : sa carte d'Aujourd'hui (B-119). */
    fun caregiverHasAction(caregiver: AccountId): Boolean = FreezerRights.caregiverHasAction(freezer, caregiver, thawedBy)

    fun bag(bag: FreezerBag) = FreezerBagResponse(
        id = bag.id.toString(),
        reference = bag.reference,
        quantityMl = bag.quantityMl,
        frozenOn = bag.frozenOn.toString(),
        expiresOn = bag.expiresOn.toString(),
        status = bag.shownStatus(freezer.today).code,
        statusAt = bag.statusAt?.toString(),
        daysLeft = bag.daysLeft(freezer.today).takeIf { bag.isInFreezer(freezer.today) },
        undoableUntil = freezer.undoableUntil(bag)?.takeIf { canUndoThawBy(thawedBy[bag.id]) }?.toString(),
        notes = bag.notes,
        enteredBy = enteredBy[bag.id]?.toString(),
    )

    /** `GET …/freezer`. */
    fun view(): FreezerResponse {
        val inFreezer = freezer.inFreezer()
        return FreezerResponse(
            today = freezer.today.toString(),
            summary = FreezerSummary(
                bagCount = inFreezer.size,
                totalMl = inFreezer.sumOf { it.quantityMl },
                nextExpiresOn = inFreezer.firstOrNull()?.expiresOn?.toString(),
                expiringSoonCount = freezer.expiringSoon().size,
            ),
            bags = inFreezer.map(::bag),
            history = freezer.history().map(::bag),
            nextReference = freezer.nextReference(),
            lastQuantityMl = lastFrozen?.quantityMl,
        )
    }

    /** `GET …/freezer/thaw-plan`. */
    fun plan(plan: ThawPlan) = ThawPlanResponse(
        targetMl = plan.targetMl,
        enough = plan.enough,
        options = plan.options.map { option ->
            ThawOptionResponse(
                bags = option.bags.map(::bag),
                totalMl = option.totalMl,
                overshootMl = option.overshootMl,
                leavesUrgent = option.leavesUrgent.map(::bag),
            )
        },
    )
}
