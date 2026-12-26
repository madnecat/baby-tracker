package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.forbiddenRole
import fr.candelaresi.serelina.app.live.freezerChanged
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagIdsRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerBagsResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.freezer.Freezer
import fr.candelaresi.serelina.domain.freezer.FreezerBag
import fr.candelaresi.serelina.domain.freezer.FreezerRights
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.freezerBags
import fr.candelaresi.serelina.persistence.household.insertFreezerBag
import fr.candelaresi.serelina.persistence.household.lockFreezer
import fr.candelaresi.serelina.persistence.household.saveFreezerBags
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/**
 * Le congélateur du foyer (B-110 ; api.md « Congélateur », écrans H2.20, H2.21, H5.9 à H5.12). Les règles sont
 * dans l'objet métier `Freezer` ; ici, la transaction, les droits, l'enregistrement et l'avis du temps réel.
 * Toujours actif, sans interrupteur (décision de Thomas du 2026-12-22, B-119). Droits ([FreezerRights], décision
 * de Thomas du 2026-12-21) : tout le monde lit ; l'aidant décongèle et annule sa propre décongélation ; le reste
 * (congeler, modifier, jeter) est aux parents.
 */
class FreezerService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `GET …/freezer` (H5.9). */
    fun read(accountId: AccountId, rawHouseholdId: String?): FreezerResponse {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { membership ->
            load(membership.householdId, accountId, membership.role, now).view()
        }
    }

    /** `POST …/freezer/bags` (H2.20, H2.21) : congeler une poche (parents). */
    fun create(accountId: AccountId, rawHouseholdId: String?, request: CreateFreezerBagRequest): FreezerBagResponse =
        write(accountId, rawHouseholdId) { household, freezer, now ->
            requireStockManager()
            val bag = freezer.freeze(FreezerBagId.random(), request.toForm()).orThrow()
            transaction.insertFreezerBag(household, bag, accountId, now)
            listOf(bag)
        }.single()

    /** `PATCH …/freezer/bags/{bagId}` (H5.10) : modifier une poche encore au congélateur (parents). */
    fun update(accountId: AccountId, rawHouseholdId: String?, rawBagId: String?, request: UpdateFreezerBagRequest): FreezerBagResponse =
        write(accountId, rawHouseholdId) { household, freezer, now ->
            requireStockManager()
            val bag = freezer.edit(bagIdOf(rawBagId), request.toChanges()).orThrow()
            save(household, listOf(bag), now)
            listOf(bag)
        }.single()

    /** `POST …/freezer/bags/{bagId}/discard` (H5.10) : jeter une poche (parents). */
    fun discard(accountId: AccountId, rawHouseholdId: String?, rawBagId: String?): FreezerBagResponse =
        write(accountId, rawHouseholdId) { household, freezer, now ->
            requireStockManager()
            val bag = freezer.discard(bagIdOf(rawBagId)).orThrow()
            save(household, listOf(bag), now)
            listOf(bag)
        }.single()

    /** `GET …/freezer/thaw-plan?targetMl=` (H5.11) : lecture seule. */
    fun plan(accountId: AccountId, rawHouseholdId: String?, rawTargetMl: String?): ThawPlanResponse {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { membership ->
            val snapshot = load(membership.householdId, accountId, membership.role, now)
            snapshot.plan(snapshot.freezer.plan(targetMlOf(rawTargetMl)).orThrow())
        }
    }

    /** `POST …/freezer/thaw` (H5.11) : décongeler, tout ou rien (parents et aidant). */
    fun thaw(accountId: AccountId, rawHouseholdId: String?, request: FreezerBagIdsRequest): FreezerBagsResponse =
        FreezerBagsResponse(
            write(accountId, rawHouseholdId) { household, freezer, now ->
                freezer.thaw(request.ids()).orThrow().also { save(household, it, now) }
            },
        )

    /** `POST …/freezer/unthaw` (H5.12) : annuler une décongélation, tout ou rien (l'aidant : la sienne seulement). */
    fun unthaw(accountId: AccountId, rawHouseholdId: String?, request: FreezerBagIdsRequest): FreezerBagsResponse =
        FreezerBagsResponse(
            write(accountId, rawHouseholdId) { household, freezer, now ->
                val ids = request.ids()
                requireCanUndo(ids)
                freezer.unthaw(ids).orThrow().also { save(household, it, now) }
            },
        )

    /**
     * Le contexte d'une écriture : la transaction, qui écrit (compte et rôle) et qui a sorti chaque poche du
     * congélateur, pour les droits de [FreezerRights]. Une poche inconnue passe les droits : `Freezer` répond `404`.
     */
    private class Writer(
        val transaction: JdbcTransaction,
        private val actor: AccountId,
        private val role: Role,
        private val thawedBy: Map<FreezerBagId, AccountId?>,
    ) {
        fun requireStockManager() {
            if (!FreezerRights.canManageStock(role)) throw forbiddenRole()
        }

        fun requireCanUndo(ids: List<FreezerBagId>) {
            if (ids.any { it in thawedBy && !FreezerRights.canUndoThaw(role, actor, thawedBy[it]) }) throw forbiddenRole()
        }

        fun save(household: HouseholdId, bags: List<FreezerBag>, now: Instant) = transaction.saveFreezerBags(household, bags, actor, now)
    }

    /**
     * Une écriture : membre du foyer, congélateur verrouillé ([lockFreezer]) puis chargé.
     * [change] rend les poches changées ; la réponse les écrit dans l'état d'après (jours restants, annulation).
     */
    private fun write(
        accountId: AccountId,
        rawHouseholdId: String?,
        change: Writer.(HouseholdId, Freezer, Instant) -> List<FreezerBag>,
    ): List<FreezerBagResponse> {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { membership ->
            val household = membership.householdId
            lockFreezer(household)
            val before = load(household, accountId, membership.role, now)
            val changed = Writer(this, accountId, membership.role, before.thawedBy).change(household, before.freezer, now)
            freezerChanged(household)
            val after = load(household, accountId, membership.role, now)
            changed.map { bag -> after.bag(after.freezer.bags.first { it.id == bag.id }) }
        }
    }

    /** Le congélateur tel que [reader], de rôle [role], peut le lire. */
    private fun JdbcTransaction.load(household: HouseholdId, reader: AccountId, role: Role, now: Instant) =
        FreezerSnapshot(freezerBags(household), checkNotNull(findHousehold(household)).timezone, now) { FreezerRights.canUndoThaw(role, reader, it) }
}
