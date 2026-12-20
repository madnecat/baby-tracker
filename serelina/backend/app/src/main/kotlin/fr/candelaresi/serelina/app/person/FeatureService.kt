package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.SetFeatureRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.setFeature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.live.LiveKind
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import java.time.Clock
import java.time.Instant

/**
 * Les fonctions à la carte d'une personne (B-106 ; écrans H6.3, H7.5 et « Fonctions d'un parent ») :
 * `PUT /households/{h}/persons/{p}/features/{feature}`. Parents seulement, pour un enfant comme pour une
 * fiche adulte. Désactiver cache les saisies sans les effacer.
 */
class FeatureService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    fun set(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, rawFeature: String?, request: SetFeatureRequest): MePerson {
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { id ->
            val personId = personIdOf(rawPersonId)
            val feature = featureOf(rawFeature)
            val person = findPerson(id, personId) ?: throw notFound()
            if (!feature.appliesTo(person.kind)) {
                invalid("feature", "This feature does not apply to this person")
            }
            setFeature(id, personId, feature, request.enabled, now)
            // Les fonctions d'un parent ne regardent pas l'aidant (il ne voit que les enfants).
            publishLive(LiveSignal.Notice(id, LiveKind.HOUSEHOLD, parentsOnly = person.kind == PersonKind.ADULT))
            personView(id, personId)
        }
    }
}
