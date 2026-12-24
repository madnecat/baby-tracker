package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import kotlinx.datetime.LocalDate

/** Ce qu'un écran du Journal demande. Deux demandes égales partagent la même réponse. */
@Immutable
internal sealed interface JournalQuery<T> {
    suspend fun load(api: SerelinaApi, key: PersonKey): ApiResult<T>

    /** Un jour entier, ou un seul type avec son résumé. */
    data class Day(val date: LocalDate, val group: JournalGroup? = null) : JournalQuery<JournalDayResponse> {
        override suspend fun load(api: SerelinaApi, key: PersonKey) = api.journalDay(key.householdId, key.personId, "$date", group?.code)
    }

    data class Week(val monday: LocalDate, val groups: Set<JournalGroup>) : JournalQuery<JournalPeriodResponse> {
        override suspend fun load(api: SerelinaApi, key: PersonKey) =
            // Dans le même ordre, quel que soit celui des appuis.
            api.journalWeek(key.householdId, key.personId, "$monday", groups.sorted().joinToString(",") { it.code })
    }

    data class Month(val start: LocalDate, val measure: JournalGroup) : JournalQuery<JournalPeriodResponse> {
        override suspend fun load(api: SerelinaApi, key: PersonKey) = api.journalMonth(key.householdId, key.personId, "$start", measure.code)
    }
}
