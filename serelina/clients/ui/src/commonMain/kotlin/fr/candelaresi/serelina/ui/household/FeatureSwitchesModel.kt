package fr.candelaresi.serelina.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import kotlinx.coroutines.launch

/** [onSaved] : relit le compte, d'où viennent les fonctions de chacun. */
internal class FeatureSwitchesModel(private val api: SerelinaApi, private val householdId: String, private val onSaved: suspend () -> Boolean) : ViewModel(), FeatureSwitches {
    private data class Key(val personId: String, val feature: String)

    /** [before] : enregistré, mais le compte n'a pas pu être relu ; vaut jusqu'à la réponse qui remplacera celle-là. */
    private class Wanted(val on: Boolean, val before: MePerson? = null)

    /** Ce qu'on vient de toucher, et que le compte ne dit pas encore. */
    private val wanted = mutableStateMapOf<Key, Wanted>()
    private val sending = mutableSetOf<Key>()

    override var problem by mutableStateOf<ApiProblem?>(null)
        private set

    override fun isOn(person: MePerson, feature: String): Boolean {
        val mine = wanted[Key(person.id, feature)]?.takeIf { it.before == null || it.before === person }
        return mine?.on ?: (feature in person.features)
    }

    override fun set(person: MePerson, feature: String, on: Boolean) {
        val key = Key(person.id, feature)
        problem = null
        wanted[key] = Wanted(on)
        // Touché de nouveau pendant l'envoi : celui qui est parti s'en occupe.
        if (!sending.add(key)) return
        viewModelScope.launch {
            var failed: ApiProblem?
            do {
                val sent = wanted.getValue(key).on
                failed = api.setFeature(householdId, key.personId, key.feature, sent).problem
            } while (failed == null && wanted.getValue(key).on != sent)
            sending -= key
            problem = failed
            val read = failed != null || onSaved()
            // Touché de nouveau pendant la relecture.
            if (key in sending) return@launch
            // Sans la nouvelle réponse, l'interrupteur garde ce qui est enregistré plutôt que de revenir en arrière.
            if (read) wanted -= key else wanted[key] = Wanted(wanted.getValue(key).on, before = person)
        }
    }

    override fun opened() {
        problem = null
    }
}
