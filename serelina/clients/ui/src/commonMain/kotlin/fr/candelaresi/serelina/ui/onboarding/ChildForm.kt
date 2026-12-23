package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Ce qu'on répond à « Naissance ». [Other] et [Expected] ouvrent la roue. */
internal enum class BirthChoice { Today, Yesterday, Other, Expected }

/** Le serveur n'accepte pas plus long. */
private const val NAME_MAX_LENGTH = 100

// Les bornes des roues. Celles de la date prévue sont celles du serveur (Child.kt).
private const val DUE_PAST_DAYS = 42
private const val DUE_AHEAD_DAYS = 300
private const val DUE_START_DAYS = 60
private const val BIRTH_PAST_YEARS = 5

/**
 * La saisie d'un enfant, à part de son affichage et de son prénom (qui est dans son champ).
 *
 * [date] : en texte ISO, pour l'état sauvegardé. [choice] : aucune au départ, une date fausse passerait inaperçue.
 */
internal data class ChildForm(
    val choice: BirthChoice? = null,
    val date: String? = null,
    val sex: ChildSex = ChildSex.Unspecified,
) {
    val expected get() = choice == BirthChoice.Expected

    /** La pastille touchée, avec la date qu'elle propose. La toucher de nouveau ne change rien. */
    fun choose(choice: BirthChoice, today: LocalDate): ChildForm {
        if (choice == this.choice) return this
        val proposed = when (choice) {
            BirthChoice.Today, BirthChoice.Other -> today
            BirthChoice.Yesterday -> today.minus(1, DateTimeUnit.DAY)
            BirthChoice.Expected -> today.plus(DUE_START_DAYS, DateTimeUnit.DAY)
        }
        return copy(choice = choice, date = proposed.toString())
    }

    /** Une valeur de la roue. */
    fun pick(date: LocalDate) = copy(date = date.toString())

    /** L'enfant à créer, ou `null` tant qu'il manque une date, ou le prénom d'un enfant déjà né. */
    fun draft(name: String): ChildDraft? {
        val day = date?.let(LocalDate::parse) ?: return null
        val cleaned = name.trim().take(NAME_MAX_LENGTH)
        if (cleaned.isEmpty() && !expected) return null
        return ChildDraft(cleaned, sex, birthDate = day.takeUnless { expected }, dueDate = day.takeIf { expected })
    }

    companion object {
        /** Les dates que propose la roue de [choice]. */
        fun wheelRange(choice: BirthChoice, today: LocalDate): ClosedRange<LocalDate> =
            if (choice == BirthChoice.Expected) {
                today.minus(DUE_PAST_DAYS, DateTimeUnit.DAY)..today.plus(DUE_AHEAD_DAYS, DateTimeUnit.DAY)
            } else {
                today.minus(BIRTH_PAST_YEARS, DateTimeUnit.YEAR)..today
            }

        /** Pour `rememberSaveable`. */
        val Saver: Saver<ChildForm, Any> = listSaver<ChildForm, String?>(
            save = { listOf(it.choice?.name, it.date, it.sex.name) },
            restore = { (choice, date, sex) -> ChildForm(choice?.let(BirthChoice::valueOf), date, ChildSex.valueOf(sex!!)) },
        )
    }
}
