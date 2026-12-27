package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TodayResponse
import kotlinx.serialization.json.JsonObject

internal const val NOW = "2026-12-20T14:20:00Z"
internal val owner = LockScreenOwner("camille", "foyer", "lea", "Léa")

internal fun timer(id: String, type: String, startedAt: String, details: String = "{}", by: String? = "camille") =
    EventResponse(id, "lea", type, startedAt, null, null, ApiJson.decodeFromString(JsonObject.serializer(), details), by, startedAt, startedAt)

internal fun today(vararg timers: EventResponse, contractions: ContractionsLastHourCard? = null) =
    TodayResponse(NOW, "lea", "day", "day", emptyList(), timers.toList(), contractionsLastHour = contractions, quickEntry = QuickEntryResponse(emptyList()))
