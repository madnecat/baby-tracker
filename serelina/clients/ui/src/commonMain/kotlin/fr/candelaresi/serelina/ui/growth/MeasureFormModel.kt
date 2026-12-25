package fr.candelaresi.serelina.ui.growth

import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/**
 * Ajoute ou corrige une mesure. [onChanged] : relit la croissance avant de dire que c'est fait, même refusée : l'écran était
 * en retard. [onUnseen] : un échec, feuille déjà fermée.
 */
internal class MeasureFormModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val onChanged: suspend () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<String>(), MeasureForm {
    /** Les ajouts restés sans réponse : l'un d'eux est peut-être arrivé, et le serveur ne reconnaît pas un second envoi. */
    private val unanswered = mutableSetOf<GrowthMeasurementRequest>()
    private var form = Panel.Measure(key.personId)

    override fun save(id: String?, measurement: GrowthMeasurementRequest) {
        if (sending) return
        form = Panel.Measure(key.personId, id)
        send { write(id, measurement).also { if (it.problem != ApiProblem.Unreachable) onChanged() } }
    }

    private suspend fun write(id: String?, measurement: GrowthMeasurementRequest): ApiResult<String> {
        if (id != null) return replace(id, measurement)
        val result = (if (unanswered.isEmpty()) null else arrived(measurement)) ?: api.addMeasurement(key.householdId, key.personId, measurement).map { it.id }
        if (result.problem == ApiProblem.Unreachable) unanswered += measurement else unanswered.clear()
        return result
    }

    private suspend fun replace(id: String, measurement: GrowthMeasurementRequest) = api.changeMeasurement(key.householdId, key.personId, id, measurement).map { it.id }

    /** Un essai d'avant est-il arrivé sans qu'on le sache ? La mesure existe alors : la corriger si [now] a changé. `null` : non. */
    private suspend fun arrived(now: GrowthMeasurementRequest): ApiResult<String>? {
        val measurements = when (val growth = api.growth(key.householdId, key.personId)) {
            is ApiResult.Success -> growth.value.measurements
            is ApiResult.Failure -> return growth
        }
        val ours = measurements.findLast { it.asSent() in unanswered } ?: return null
        return if (now == ours.asSent()) ApiResult.Success(ours.id) else replace(ours.id, now)
    }

    private fun GrowthMeasurementResponse.asSent() = GrowthMeasurementRequest(measuredOn, weightG, lengthMm, headCircumferenceMm)

    override fun forget() {
        super.forget()
        unanswered.clear()
    }

    override fun unseen(result: ApiResult<String>) {
        notSaved(form, result)?.let(onUnseen)
    }
}
