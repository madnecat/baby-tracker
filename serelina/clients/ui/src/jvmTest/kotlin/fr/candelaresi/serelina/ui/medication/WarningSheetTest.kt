package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.MedicationStateResponse
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.TimeZone

/** Le titre de l'avertissement, selon la dernière dose. En français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class WarningSheetTest {
    private val clock = HouseholdClock(TimeZone.UTC)

    private fun titleIs(french: String, english: String, intervalMinutes: Int?, last: Duration) = runDesktopComposeUiTest {
        val given = (clock.now() - last).toString()
        val state = MedicationStateResponse(true, dosesLast24h = 1, lastGivenAt = given, recentDoseTimes = listOf(given))
        val medication = MedicationResponse("m", "lea", "Ibuprofène", "ibuprofen", 2.5, "ml", intervalMinutes, daily = false, null, state)
        setContent {
            CompositionLocalProvider(LocalHouseholdClock provides clock) {
                SerelinaTheme { Column { WarningSheet(medication, {}, {}) } }
            }
        }
        onNode(hasText(french) or hasText(english)).assertIsDisplayed()
    }

    @Test
    fun la_regle_n_est_pas_passee() = titleIs("Plus tôt que prévu sur la fiche", "Sooner than the card says", 360, 2.hours)

    @Test
    fun une_dose_vient_d_etre_notee() = titleIs("Une dose vient d’être notée", "A dose was just logged", null, 20.minutes)

    /** Toutes les 6 h, la dernière il y a 7 h : on en note une d'il y a 3 h. */
    @Test
    fun une_dose_ancienne_ne_vient_pas_d_etre_notee() = titleIs("Une dose est déjà notée", "A dose is already logged", 360, 7.hours)
}
