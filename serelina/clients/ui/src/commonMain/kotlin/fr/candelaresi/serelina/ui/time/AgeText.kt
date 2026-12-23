package fr.candelaresi.serelina.ui.time

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.age_days
import fr.candelaresi.serelina.ui.resources.age_months
import fr.candelaresi.serelina.ui.resources.age_weeks
import fr.candelaresi.serelina.ui.resources.age_years
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.yearsUntil
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.pluralStringResource

/** L'âge comme on le dit : en jours la première quinzaine, en semaines jusqu'à deux mois, puis en mois jusqu'à deux ans. */
internal data class Age(val count: Int, val step: Step) {
    internal enum class Step(val text: PluralStringResource) {
        Days(Res.plurals.age_days),
        Weeks(Res.plurals.age_weeks),
        Months(Res.plurals.age_months),
        Years(Res.plurals.age_years),
    }

    companion object {
        fun of(birth: LocalDate, today: LocalDate): Age {
            val days = birth.daysUntil(today).coerceAtLeast(0)
            val months = birth.monthsUntil(today)
            return when {
                days < 14 -> Age(days, Step.Days)
                months < 2 -> Age(days / 7, Step.Weeks)
                months < 24 -> Age(months, Step.Months)
                else -> Age(birth.yearsUntil(today), Step.Years)
            }
        }
    }
}

/** « 3 mois », « 3 ans ». */
@Composable
internal fun ageText(age: Age): String = pluralStringResource(age.step.text, age.count, age.count)
