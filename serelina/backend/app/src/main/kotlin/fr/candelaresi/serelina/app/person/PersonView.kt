package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.persistence.household.PersonRow

/**
 * Une personne telle que l'API la montre (`GET /me`, `GET /households/{h}`, et les réponses des routes
 * des enfants et des fonctions, B-106) : un seul format, pour que l'app n'ait qu'une forme à lire.
 */
internal fun PersonRow.toMePerson() = MePerson(
    id = id.value.toString(),
    kind = kind,
    displayName = displayName,
    sex = sex,
    birthDate = birthDate?.toString(),
    dueDate = dueDate?.toString(),
    accountId = accountId?.value?.toString(),
    growthReference = growthReference,
    features = features.map { it.code },
)
