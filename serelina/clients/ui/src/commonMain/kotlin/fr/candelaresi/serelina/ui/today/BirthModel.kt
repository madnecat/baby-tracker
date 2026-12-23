package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.onboarding.ChildForm

/** Enregistre la naissance d'un enfant à venir. [done] : l'enfant est né, ici ou sur le téléphone de l'autre parent. */
internal class BirthModel(private val api: SerelinaApi, private val session: AccountSession, private val key: PersonKey) : FormModel<Unit>() {
    fun save(form: ChildForm, name: String) {
        val child = form.draft(name) ?: return
        val birthDate = child.birthDate ?: return
        send {
            val result = api.recordBirth(key.householdId, key.personId, BirthRequest(birthDate.toString(), child.name, child.sex.code))
            when {
                // Il a maintenant une date de naissance et peut-être un prénom : les en-têtes et les menus doivent suivre.
                result is ApiResult.Success || result.problem.refusal == ErrorCode.ALREADY_BORN -> {
                    session.refresh()
                    ApiResult.Success(Unit)
                }
                else -> ApiResult.Failure(result.problem!!)
            }
        }
    }
}
