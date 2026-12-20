package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.persistence.queryList
import fr.candelaresi.serelina.persistence.update
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// Le dépôt des personnes d'un foyer, pour ce qu'en lisent B-103 et B-105 : la liste, et la fiche adulte
// d'un parent. Les enfants (créer, modifier, jour J) viennent avec B-106 (enfants et fonctions).

data class PersonRow(
    val id: PersonId,
    val kind: String,
    val displayName: String,
    val sex: String?,
    val birthDate: LocalDate?,
    val dueDate: LocalDate?,
    /** Le compte du parent à qui est cette fiche adulte ; vide pour un enfant et pour la fiche d'un ancien parent. */
    val accountId: AccountId? = null,
) {
    override fun toString(): String = "PersonRow(id=$id, kind=$kind)"
}

/**
 * Les personnes du foyer déclaré, enfants d'abord, puis par date de création. [childrenOnly] : la vue d'un aidant.
 * Une fiche adulte porte le compte du parent qui l'a (adhésion) ; celle d'un membre retiré ou devenu aidant
 * reste dans le foyer avec ses saisies, sans compte (B-105).
 */
fun JdbcTransaction.listPersons(childrenOnly: Boolean): List<PersonRow> =
    queryList(
        """SELECT p.id, p.kind, p.display_name, p.sex, p.birth_date, p.due_date, m.account_id FROM persons p
           LEFT JOIN memberships m ON m.household_id = p.household_id AND m.person_id = p.id
           WHERE (? = false OR p.kind = 'child')
           ORDER BY p.kind DESC, p.created_at, p.id""",
        childrenOnly,
    ) {
        PersonRow(
            id = PersonId(it.getObject("id", UUID::class.java)),
            kind = it.getString("kind"),
            displayName = it.getString("display_name"),
            sex = it.getString("sex"),
            birthDate = it.getObject("birth_date", LocalDate::class.java),
            dueDate = it.getObject("due_date", LocalDate::class.java),
            accountId = it.getObject("account_id", UUID::class.java)?.let(::AccountId),
        )
    }

/** La fiche adulte d'un parent dans le foyer déclaré (ses propres contractions, médicaments, températures). */
fun JdbcTransaction.insertAdultPerson(householdId: HouseholdId, displayName: String, now: Instant): PersonId {
    val person = PersonId.random()
    update(
        "INSERT INTO persons (household_id, id, kind, display_name, created_at, updated_at) VALUES (?, ?, 'adult', ?, ?, ?)",
        householdId.value, person.value, displayName, now, now,
    )
    return person
}
