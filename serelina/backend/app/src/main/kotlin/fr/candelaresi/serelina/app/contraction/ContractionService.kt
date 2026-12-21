package fr.candelaresi.serelina.app.contraction

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.contractions
import fr.candelaresi.serelina.persistence.household.findPerson
import java.time.Clock
import java.time.Instant

/**
 * Les contractions de la personne enceinte (B-111 ; api.md « Journal », écrans H8.1, H8.4 à H8.6). Les règles
 * sont dans le domaine (`ContractionSeries`, `ContractionWindow`) ; ici, la transaction et les droits. Noter,
 * arrêter, corriger ou annuler une contraction passe par les saisies (`EventService`, type `contraction`), qui
 * envoient déjà l'avis `event` du temps réel.
 *
 * Parents seulement (un écran du Journal, comme `journal/day` ; un aidant ne voit d'ailleurs pas les fiches
 * adultes) : `403 FORBIDDEN_ROLE`. Fiche adulte seulement : une fiche d'enfant répond `404`. Lisible même si
 * « Grossesse et contractions » est retirée : après la naissance, l'historique reste dans le Journal
 * (design/decisions.md).
 */
class ContractionService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `GET …/persons/{p}/contractions?series=` : les séries, la dernière heure, la série demandée (ou la plus récente). */
    fun read(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, rawSeries: String?): ContractionsResponse {
        val personId = personIdOf(rawPersonId)
        val series = seriesIdOf(rawSeries)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            if (findPerson(household, personId)?.kind != PersonKind.ADULT) throw notFound()
            contractionsView(contractions(household, personId), now, series)
        }
    }
}
