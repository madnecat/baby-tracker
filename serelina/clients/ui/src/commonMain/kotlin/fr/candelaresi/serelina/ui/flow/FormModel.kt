package fr.candelaresi.serelina.ui.flow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import kotlinx.coroutines.launch

/**
 * Un écran qui envoie quelque chose : l'appel en cours, et son échec.
 *
 * Dans un `ViewModel`, ils survivent à une fenêtre recréée (déplier un téléphone Android). [done] est la réponse
 * attendue ; l'écran l'observe avec [OnDone] pour passer à la suite.
 */
internal abstract class FormModel<T> : ViewModel() {
    var sending by mutableStateOf(false)
        private set
    var problem by mutableStateOf<ApiProblem?>(null)
        private set
    var done by mutableStateOf<T?>(null)
        private set

    /** Le code du refus, s'il y en a un que l'app connaît. */
    val refusal: ErrorCode? get() = problem.refusal

    /** Le champ que le serveur juge invalide : son erreur s'écrit sous lui. */
    val refusedField: String?
        get() = (problem as? ApiProblem.Refused)?.takeIf { it.code == ErrorCode.VALIDATION_FAILED }?.field

    /** Un second appui pendant l'envoi ne fait rien. */
    protected fun send(call: suspend () -> ApiResult<T>) {
        if (sending) return
        sending = true
        viewModelScope.launch {
            val result = call()
            problem = result.problem
            if (result is ApiResult.Success) done = result.value
            sending = false
        }
    }

    /** L'écran est passé à la suite : y revenir ne doit pas y repasser. */
    fun consumeDone() {
        done = null
    }
}

/** Appelle [action] une fois, quand [model] a reçu sa réponse. */
@Composable
internal fun <T : Any> OnDone(model: FormModel<T>, action: (T) -> Unit) {
    val done = model.done
    LaunchedEffect(done) {
        if (done == null) return@LaunchedEffect
        model.consumeDone()
        action(done)
    }
}
