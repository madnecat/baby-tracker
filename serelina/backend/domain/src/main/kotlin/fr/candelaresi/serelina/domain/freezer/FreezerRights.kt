package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.household.Role

/**
 * Qui peut toucher au congélateur (décision de Thomas du 2026-12-21, B-110). L'aidant ne tire pas de lait :
 * il n'a pas de stock à gérer. Son seul geste est de **décongeler** une poche pour un biberon, et d'annuler
 * **sa propre** décongélation (une erreur de clic). Congeler, modifier, jeter, annuler la décongélation d'un
 * autre : les parents. Tout le monde lit la vue et les suggestions.
 */
object FreezerRights {
    /** Congeler, modifier, jeter une poche : parents seulement. */
    fun canManageStock(role: Role): Boolean = role.managesHousehold

    /** Annuler la décongélation d'une poche : un parent, ou l'aidant qui l'a décongelée ([thawedBy]). */
    fun canUndoThaw(role: Role, actor: AccountId, thawedBy: AccountId?): Boolean = role.managesHousehold || thawedBy == actor

    /**
     * L'aidant [caregiver] a quelque chose à faire au congélateur : une poche à décongeler, ou une décongélation à lui
     * encore annulable (même s'il vient de prendre la dernière poche). Sinon, pas de carte Congélateur dans son
     * Aujourd'hui (décision de Thomas du 2026-12-22, B-119). [thawedBy] : qui a sorti chaque poche.
     */
    fun caregiverHasAction(freezer: Freezer, caregiver: AccountId, thawedBy: Map<FreezerBagId, AccountId?>): Boolean =
        freezer.inFreezer().isNotEmpty() ||
            freezer.bags.any { freezer.undoableUntil(it) != null && canUndoThaw(Role.CAREGIVER, caregiver, thawedBy[it.id]) }
}
