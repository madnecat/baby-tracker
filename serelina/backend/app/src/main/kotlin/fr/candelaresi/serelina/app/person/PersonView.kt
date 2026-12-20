package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.persistence.household.PersonRow
import fr.candelaresi.serelina.persistence.household.findPerson
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * Une personne telle que l'API la montre (`GET /me`, `GET /households/{h}`, et les réponses des routes
 * des enfants et des fonctions, B-106) : un seul format, pour que l'app n'ait qu'une forme à lire.
 */
internal fun PersonRow.toMePerson() = MePerson(
    id = id.value.toString(),
    kind = kind.code,
    displayName = displayName,
    sex = sex?.code,
    birthDate = birthDate?.toString(),
    dueDate = dueDate?.toString(),
    accountId = accountId?.value?.toString(),
    growthReference = growthReference?.code,
    features = features.map { it.code },
)

/** La personne [personId] du foyer déclaré, relue après un changement : la réponse des routes de B-106. */
internal fun JdbcTransaction.personView(householdId: HouseholdId, personId: PersonId): MePerson =
    checkNotNull(findPerson(householdId, personId)).toMePerson()
