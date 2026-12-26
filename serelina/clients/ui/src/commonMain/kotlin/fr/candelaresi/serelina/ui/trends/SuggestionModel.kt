package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.today.NightAndNapsSuggestion
import kotlinx.coroutines.launch

/** « Activer » ou « Plus tard », depuis les Tendances. [onAnswered] : relit les Tendances et Aujourd'hui, où la même carte est montrée. */
internal class SuggestionModel(api: SerelinaApi, key: PersonKey, private val onAnswered: suspend () -> Unit) : ViewModel(), SuggestionAnswer {
    private val suggestion = NightAndNapsSuggestion(api, key)

    override var answering by mutableStateOf<Boolean?>(null)
        private set
    override var problem by mutableStateOf<ApiProblem?>(null)
        private set

    override fun answer(accept: Boolean) {
        if (answering != null) return
        answering = accept
        viewModelScope.launch {
            problem = suggestion.answer(accept).problem
            if (problem == null) onAnswered()
            answering = null
        }
    }
}
