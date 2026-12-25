package fr.candelaresi.serelina.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.time.KnownNight
import fr.candelaresi.serelina.ui.time.NightRange

/** Tient à jour la plage de nuit gardée sur l'appareil, pour la prochaine ouverture. Réservé aux parents, comme l'appel. */
internal class NightRangeModel(api: SerelinaApi, live: LiveUpdates, night: KnownNight, householdId: String) : ViewModel() {
    init {
        live.resource(viewModelScope, LiveKind.HOUSEHOLD) {
            api.household(householdId).also { answer ->
                val household = (answer as? ApiResult.Success)?.value ?: return@also
                NightRange.of(household.nightStart, household.nightEnd, household.timezone)?.let(night::received)
            }
        }
    }
}
