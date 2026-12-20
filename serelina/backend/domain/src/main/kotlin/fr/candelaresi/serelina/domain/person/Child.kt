package fr.candelaresi.serelina.domain.person

import fr.candelaresi.serelina.domain.PersonId
import java.time.LocalDate

/**
 * Un enfant du foyer : l'objet métier de B-106 (DDD léger ; api.md « Personnes et fonctions à la carte »,
 * écrans H7.4, H7.4 bis, H5.3 et H7.10).
 *
 * Il garde les règles qui doivent toujours tenir :
 * - un enfant est **né** (date de naissance) ou **à venir** (date prévue seulement) ;
 * - un enfant né a toujours un prénom ; « à venir », le prénom est facultatif (H7.4 « facultatif si à venir ») ;
 *   un prénom n'a jamais de caractère de contrôle (comme celui d'un compte, `AccountRules`) ;
 * - la naissance n'est jamais dans le futur ; une date prévue choisie (création, modification) est plausible
 *   ([DUE_DATE_PAST_DAYS], [DUE_DATE_AHEAD_DAYS]) : une date déjà enregistrée n'est pas rejugée, sinon un bébé
 *   en retard ne pourrait plus être renommé ;
 * - la référence OMS ne sert que quand le sexe est « non précisé » (H4.7). Elle est gardée si le sexe change :
 *   « demandée une seule fois », même si l'on revient à « non précisé ».
 *
 * Après le jour J, la date prévue est gardée (sans usage en v1.0).
 * « Aujourd'hui » est le jour du fuseau du foyer, passé par le service. Ni base ni HTTP ici.
 */
data class Child(
    val id: PersonId,
    val displayName: String?,
    val sex: Sex,
    val birthDate: LocalDate?,
    val dueDate: LocalDate?,
    val growthReference: GrowthReference?,
) {
    /** « À venir » : pas encore de date de naissance. */
    val isExpected: Boolean get() = birthDate == null

    override fun toString(): String = "Child(id=$id)"

    /**
     * `PATCH …/persons/{p}` : seuls les champs non nuls changent. Un prénom vide efface le prénom (permis
     * seulement « à venir »). La date de naissance d'un enfant à venir passe par le jour J ([born]).
     */
    fun edit(changes: ChildChanges, today: LocalDate): ChildResult {
        if (changes.birthDate != null && isExpected) return ChildResult.Invalid(ChildProblem.USE_BIRTH)
        if (changes.dueDate != null && !isExpected) return ChildResult.Invalid(ChildProblem.DUE_DATE_AFTER_BIRTH)
        return validated(
            copy(
                displayName = if (changes.displayName != null) cleanName(changes.displayName) else displayName,
                sex = changes.sex ?: sex,
                birthDate = changes.birthDate ?: birthDate,
                dueDate = changes.dueDate ?: dueDate,
                growthReference = changes.growthReference ?: growthReference,
            ),
            today,
            dueDateChosen = changes.dueDate != null,
        )
    }

    /** `POST …/persons/{p}/birth` (H7.10) : la date seule, sans heure ; prénom obligatoire, sexe facultatif. */
    fun born(birthDate: LocalDate, displayName: String?, sex: Sex?, today: LocalDate): ChildResult {
        if (!isExpected) return ChildResult.Invalid(ChildProblem.ALREADY_BORN)
        return validated(
            copy(
                displayName = cleanName(displayName) ?: this.displayName,
                sex = sex ?: this.sex,
                birthDate = birthDate,
            ),
            today,
            dueDateChosen = false,
        )
    }

    companion object {
        /** Le prénom le plus long (contrainte de la base, en caractères). */
        const val NAME_MAX_LENGTH = 100

        /** Une date prévue peut être passée de 6 semaines au plus (un bébé en retard), avant le jour J. */
        const val DUE_DATE_PAST_DAYS = 42L

        /** Et dans 10 mois au plus (une grossesse qui commence). */
        const val DUE_DATE_AHEAD_DAYS = 300L

        /** `POST /households/{h}/persons` : un enfant né ([birthDate]) **ou** à venir ([dueDate]), jamais les deux. */
        fun create(
            id: PersonId,
            displayName: String?,
            sex: Sex,
            birthDate: LocalDate?,
            dueDate: LocalDate?,
            growthReference: GrowthReference?,
            today: LocalDate,
        ): ChildResult = when {
            birthDate == null && dueDate == null -> ChildResult.Invalid(ChildProblem.DATE_REQUIRED)
            birthDate != null && dueDate != null -> ChildResult.Invalid(ChildProblem.TWO_DATES)
            else -> validated(Child(id, cleanName(displayName), sex, birthDate, dueDate, growthReference), today, dueDateChosen = true)
        }

        /** [dueDateChosen] : la date prévue vient d'être choisie, et doit donc être plausible aujourd'hui. */
        private fun validated(child: Child, today: LocalDate, dueDateChosen: Boolean): ChildResult {
            val name = child.displayName
            val dueDate = child.dueDate
            val problem = when {
                name != null && name.codePointCount(0, name.length) > NAME_MAX_LENGTH -> ChildProblem.NAME_TOO_LONG
                name != null && name.any { it.isISOControl() } -> ChildProblem.NAME_INVALID
                name == null && !child.isExpected -> ChildProblem.NAME_REQUIRED
                child.birthDate != null && child.birthDate.isAfter(today) -> ChildProblem.BIRTH_IN_FUTURE
                dueDateChosen && dueDate != null && !dueDateIsPlausible(dueDate, today) -> ChildProblem.DUE_DATE_OUT_OF_RANGE
                else -> null
            }
            return if (problem == null) ChildResult.Valid(child) else ChildResult.Invalid(problem)
        }

        private fun dueDateIsPlausible(dueDate: LocalDate, today: LocalDate): Boolean =
            !dueDate.isBefore(today.minusDays(DUE_DATE_PAST_DAYS)) && !dueDate.isAfter(today.plusDays(DUE_DATE_AHEAD_DAYS))

        /** Sans espaces autour ; vide ou blanc devient « pas de prénom ». */
        private fun cleanName(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }
    }
}

/** Ce que `PATCH …/persons/{p}` peut changer ; `null` : inchangé. */
data class ChildChanges(
    val displayName: String? = null,
    val sex: Sex? = null,
    val birthDate: LocalDate? = null,
    val dueDate: LocalDate? = null,
    val growthReference: GrowthReference? = null,
) {
    override fun toString(): String = "ChildChanges(***)"
}

/** Le résultat d'une création ou d'un changement d'enfant. */
sealed interface ChildResult {
    data class Valid(val child: Child) : ChildResult

    data class Invalid(val problem: ChildProblem) : ChildResult
}

/** Pourquoi un enfant est refusé ; [field] est le champ de la requête à montrer en erreur. */
enum class ChildProblem(val field: String) {
    NAME_REQUIRED("displayName"),
    NAME_TOO_LONG("displayName"),

    /** Un caractère de contrôle (retour à la ligne, caractère nul…) : refusé, comme pour un compte. */
    NAME_INVALID("displayName"),
    DATE_REQUIRED("birthDate"),
    TWO_DATES("dueDate"),
    BIRTH_IN_FUTURE("birthDate"),
    DUE_DATE_OUT_OF_RANGE("dueDate"),

    /** Une naissance s'enregistre par le jour J (`…/birth`), pas par `PATCH`. */
    USE_BIRTH("birthDate"),

    /** Un enfant né n'a plus de date prévue à changer. */
    DUE_DATE_AFTER_BIRTH("dueDate"),

    /** Le jour J d'un enfant déjà né (`409 ALREADY_BORN`). */
    ALREADY_BORN("birthDate"),
}

/**
 * Après une naissance, « Grossesse et contractions » se masque sur les fiches adultes (l'historique
 * reste), sauf s'il reste un autre enfant à venir dans le foyer (une autre grossesse).
 */
fun contractionsEndAfterBirth(expectedChildrenLeft: Int): Boolean = expectedChildrenLeft == 0
