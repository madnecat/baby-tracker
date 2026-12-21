package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.live.freezerChanged
import fr.candelaresi.serelina.app.live.householdChanged
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagIdsRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerBagsResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.SetFreezerEnabledRequest
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.freezer.Freezer
import fr.candelaresi.serelina.domain.freezer.FreezerBag
import fr.candelaresi.serelina.persistence.household.FreezerBagRow
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.freezerBags
import fr.candelaresi.serelina.persistence.household.insertFreezerBag
import fr.candelaresi.serelina.persistence.household.lockFreezer
import fr.candelaresi.serelina.persistence.household.saveFreezerBags
import fr.candelaresi.serelina.persistence.household.setFreezerEnabled
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/**
 * Le congélateur du foyer (B-110 ; api.md « Congélateur », écrans H2.20, H2.21, H5.9 à H5.12). Les règles sont
 * dans l'objet métier `Freezer` ; ici, la transaction, les droits, l'interrupteur, l'enregistrement et l'avis
 * du temps réel. Parents et aidant (P+A), sauf l'interrupteur (parents). Interrupteur coupé : la vue se lit
 * encore, toute écriture répond `FEATURE_DISABLED` ; les poches sont gardées.
 */
class FreezerService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `GET …/freezer` (H5.9). */
    fun read(accountId: AccountId, rawHouseholdId: String?): FreezerResponse {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { membership ->
            val household = membership.householdId
            load(household, now).view(enabled(household))
        }
    }

    /** `PUT …/freezer/enabled` (Foyer → Congélateur) : parents seulement. */
    fun setEnabled(accountId: AccountId, rawHouseholdId: String?, request: SetFreezerEnabledRequest): FreezerResponse {
        val now = Instant.now(clock)
        return access.inParentHouseholdLocked(accountId, rawHouseholdId) { household ->
            if (setFreezerEnabled(household, request.enabled, now)) {
                freezerChanged(household)
                // `GET /me` porte l'interrupteur (tuile du +, cartes d'Aujourd'hui) : les apps le rechargent.
                householdChanged(household)
            }
            load(household, now).view(request.enabled)
        }
    }

    /** `POST …/freezer/bags` (H2.20, H2.21) : congeler une poche. */
    fun create(accountId: AccountId, rawHouseholdId: String?, request: CreateFreezerBagRequest): FreezerBagResponse =
        write(accountId, rawHouseholdId) { household, freezer, now ->
            val bag = freezer.freeze(FreezerBagId.random(), request.toForm()).orThrow()
            insertFreezerBag(household, bag, accountId, now)
            listOf(bag)
        }.single()

    /** `PATCH …/freezer/bags/{bagId}` (H5.10) : modifier une poche encore au congélateur. */
    fun update(accountId: AccountId, rawHouseholdId: String?, rawBagId: String?, request: UpdateFreezerBagRequest): FreezerBagResponse =
        write(accountId, rawHouseholdId) { household, freezer, now ->
            val bag = freezer.edit(bagIdOf(rawBagId), request.toChanges()).orThrow()
            saveFreezerBags(household, listOf(bag), now)
            listOf(bag)
        }.single()

    /** `POST …/freezer/bags/{bagId}/discard` (H5.10) : jeter une poche. */
    fun discard(accountId: AccountId, rawHouseholdId: String?, rawBagId: String?): FreezerBagResponse =
        write(accountId, rawHouseholdId) { household, freezer, now ->
            val bag = freezer.discard(bagIdOf(rawBagId)).orThrow()
            saveFreezerBags(household, listOf(bag), now)
            listOf(bag)
        }.single()

    /** `GET …/freezer/thaw-plan?targetMl=` (H5.11) : lecture seule. */
    fun plan(accountId: AccountId, rawHouseholdId: String?, rawTargetMl: String?): ThawPlanResponse {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { membership ->
            val snapshot = load(membership.householdId, now)
            snapshot.plan(snapshot.freezer.plan(targetMlOf(rawTargetMl)).orThrow())
        }
    }

    /** `POST …/freezer/thaw` (H5.11) : décongeler, tout ou rien. */
    fun thaw(accountId: AccountId, rawHouseholdId: String?, request: FreezerBagIdsRequest): FreezerBagsResponse =
        FreezerBagsResponse(
            write(accountId, rawHouseholdId) { household, freezer, now ->
                freezer.thaw(request.ids()).orThrow().also { saveFreezerBags(household, it, now) }
            },
        )

    /** `POST …/freezer/unthaw` (H5.12) : annuler une décongélation, tout ou rien. */
    fun unthaw(accountId: AccountId, rawHouseholdId: String?, request: FreezerBagIdsRequest): FreezerBagsResponse =
        FreezerBagsResponse(
            write(accountId, rawHouseholdId) { household, freezer, now ->
                freezer.unthaw(request.ids()).orThrow().also { saveFreezerBags(household, it, now) }
            },
        )

    /**
     * Une écriture : membre du foyer, interrupteur activé, congélateur verrouillé ([lockFreezer]) puis chargé.
     * [change] rend les poches changées ; la réponse les écrit dans l'état d'après (jours restants, annulation).
     */
    private fun write(
        accountId: AccountId,
        rawHouseholdId: String?,
        change: JdbcTransaction.(HouseholdId, Freezer, Instant) -> List<FreezerBag>,
    ): List<FreezerBagResponse> {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { membership ->
            val household = membership.householdId
            if (!enabled(household)) throw freezerDisabled()
            lockFreezer(household)
            val before = freezerBags(household)
            val changed = change(household, load(household, now, before).freezer, now)
            freezerChanged(household)
            val after = load(household, now, freezerBags(household))
            changed.map { bag -> after.bag(after.freezer.bags.first { it.id == bag.id }) }
        }
    }

    private fun JdbcTransaction.load(household: HouseholdId, now: Instant, rows: List<FreezerBagRow> = freezerBags(household)) =
        FreezerSnapshot(Freezer(rows.map { it.bag }, checkNotNull(findHousehold(household)).timezone, now), rows)

    private fun JdbcTransaction.enabled(household: HouseholdId): Boolean = checkNotNull(findHousehold(household)).freezerEnabled
}
