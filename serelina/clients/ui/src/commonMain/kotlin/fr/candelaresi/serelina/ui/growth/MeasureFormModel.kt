package fr.candelaresi.serelina.ui.growth

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/** [onChanged] : relit la croissance, avant de dire que c'est fait. [onUnseen] : un échec, feuille déjà fermée. */
internal class MeasureFormModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val onChanged: suspend () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<String>(), MeasureForm {
    /** Un ajout resté sans réponse : il est peut-être arrivé, et le serveur ne reconnaît pas un second envoi. */
    private var unanswered: GrowthMeasurementRequest? = null
    private var form: Panel = Panel.Measure(key.personId)

    override fun save(id: String?, measurement: GrowthMeasurementRequest) = write(Panel.Measure(key.personId, id)) {
        if (id != null) return@write replace(id, measurement)
        val before = unanswered
        val result = before?.let { arrived(it, measurement) } ?: api.addMeasurement(key.householdId, key.personId, measurement).map { it.id }
        // Un premier essai sans réponse le reste : c'est lui qu'il faudra chercher.
        unanswered = (before ?: measurement).takeIf { result.problem == ApiProblem.Unreachable }
        result
    }

    private suspend fun replace(id: String, measurement: GrowthMeasurementRequest) = api.changeMeasurement(key.householdId, key.personId, id, measurement).map { it.id }

    /** L'essai d'avant est-il arrivé sans qu'on le sache ? La mesure existe alors : la corriger si [now] a changé. `null` : non. */
    private suspend fun arrived(before: GrowthMeasurementRequest, now: GrowthMeasurementRequest): ApiResult<String>? {
        val measurements = when (val growth = api.growth(key.householdId, key.personId)) {
            is ApiResult.Success -> growth.value.measurements
            is ApiResult.Failure -> return growth
        }
        val ours = measurements.findLast { GrowthMeasurementRequest(it.measuredOn, it.weightG, it.lengthMm, it.headCircumferenceMm) == before } ?: return null
        return if (now == before) ApiResult.Success(ours.id) else replace(ours.id, now)
    }

    override fun remove(id: String) = write(Panel.RemoveMeasure(key.personId, id)) {
        val result = api.removeMeasurement(key.householdId, key.personId, id)
        // Déjà supprimée, par l'autre parent ou par un essai resté sans réponse : c'est ce qu'on voulait.
        if (result.problem.refusal == ErrorCode.NOT_FOUND) ApiResult.Success(id) else result.map { id }
    }

    private fun write(panel: Panel, call: suspend () -> ApiResult<String>) {
        if (sending) return
        form = panel
        // Même refusée : la mesure a changé entre-temps, l'écran était en retard.
        send { call().also { if (it.problem != ApiProblem.Unreachable) onChanged() } }
    }

    override fun forget() {
        super.forget()
        unanswered = null
    }

    override fun unseen(result: ApiResult<String>) {
        notSaved(form, result)?.let(onUnseen)
    }
}
