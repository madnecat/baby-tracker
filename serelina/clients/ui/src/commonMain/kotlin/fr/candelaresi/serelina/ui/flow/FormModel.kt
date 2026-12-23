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

/** Un envoi : en cours, refusé, ou abouti. Fait par un [FormModel], ou joué par la page de démonstration. */
internal interface Sending<out T> {
    val sending: Boolean
    val problem: ApiProblem?

    /** La réponse attendue, que l'écran observe avec [OnDone] pour passer à la suite. */
    val done: T?

    /** L'écran est passé à la suite : y revenir ne doit pas y repasser. */
    fun consumeDone()

    /** La feuille vient de s'ouvrir : ce qui s'est passé dans la précédente ne la concerne pas. */
    fun forget()
}

/**
 * Un écran qui envoie quelque chose : l'appel en cours, et son échec.
 *
 * Dans un `ViewModel`, ils survivent à une fenêtre recréée (déplier un téléphone Android).
 */
internal abstract class FormModel<T> : ViewModel(), Sending<T> {
    final override var sending by mutableStateOf(false)
        private set
    final override var problem by mutableStateOf<ApiProblem?>(null)
        private set
    final override var done by mutableStateOf<T?>(null)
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

    override fun consumeDone() {
        done = null
    }

    override fun forget() {
        problem = null
        done = null
    }
}

/** Appelle [action] une fois, quand [model] a reçu sa réponse. */
@Composable
internal fun <T : Any> OnDone(model: Sending<T>, action: (T) -> Unit) {
    val done = model.done
    LaunchedEffect(done) {
        if (done == null) return@LaunchedEffect
        model.consumeDone()
        action(done)
    }
}
