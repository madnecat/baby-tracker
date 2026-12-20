package fr.candelaresi.serelina.persistence.household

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
) {
    override fun toString(): String = "PersonRow(id=$id, kind=$kind)"
}

/** Les personnes du foyer déclaré, enfants d'abord, puis par date de création. [childrenOnly] : la vue d'un aidant. */
fun JdbcTransaction.listPersons(childrenOnly: Boolean): List<PersonRow> =
    queryList(
        """SELECT id, kind, display_name, sex, birth_date, due_date FROM persons
           WHERE (? = false OR kind = 'child')
           ORDER BY kind DESC, created_at, id""",
        childrenOnly,
    ) {
        PersonRow(
            id = PersonId(it.getObject("id", UUID::class.java)),
            kind = it.getString("kind"),
            displayName = it.getString("display_name"),
            sex = it.getString("sex"),
            birthDate = it.getObject("birth_date", LocalDate::class.java),
            dueDate = it.getObject("due_date", LocalDate::class.java),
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
