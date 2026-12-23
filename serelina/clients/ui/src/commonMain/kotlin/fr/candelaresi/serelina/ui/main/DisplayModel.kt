package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Ce que ce compte choisit d'afficher : la personne, et ses cartes d'Aujourd'hui. Le serveur le garde pour ses autres
 * appareils ; ici, le dernier choix fait sur cet appareil l'emporte, sans attendre de réponse.
 */
internal class DisplayModel(private val api: SerelinaApi, private val settings: LocalSettings, private val householdId: String) : ViewModel() {
    var personId by mutableStateOf(settings.read(SettingKeys.DISPLAYED_PERSON))
        private set

    /** `null` : pas encore reçu. */
    var cards by mutableStateOf<TodayCardsPreferences?>(null)
        private set

    /** Les cartes n'ont pas pu être lues, ou leur dernier changement n'a pas été enregistré. */
    var problem by mutableStateOf<ApiProblem?>(null)
        private set

    /** Une seule place : dix appuis pendant un envoi n'en font qu'un de plus, avec le dernier réglage. */
    private val changes = Channel<() -> Unit>(Channel.CONFLATED)

    init {
        load()
        viewModelScope.launch { for (onSaved in changes) save(onSaved) }
    }

    /** Au démarrage, et par « Réessayer ». */
    fun load() {
        viewModelScope.launch {
            val result = api.displayPreferences(householdId)
            problem = result.problem
            val known = (result as? ApiResult.Success)?.value ?: return@launch
            personId = personId ?: known.displayedPersonId
            cards = cards ?: known.todayCards
        }
    }

    fun show(person: MePerson) {
        personId = person.id
        settings.write(SettingKeys.DISPLAYED_PERSON, person.id)
        // Un échec ne gêne que les autres appareils : rien à dire ici.
        viewModelScope.launch { api.changeDisplayPreferences(householdId, PatchDisplayPreferencesRequest(displayedPersonId = person.id)) }
    }

    /** [onSaved] : Aujourd'hui se recharge, avec le nouvel ordre. */
    fun change(cards: TodayCardsPreferences, onSaved: () -> Unit) {
        this.cards = cards
        changes.trySend(onSaved)
    }

    private suspend fun save(onSaved: () -> Unit) {
        val result = api.changeDisplayPreferences(householdId, PatchDisplayPreferencesRequest(todayCards = cards))
        problem = result.problem
        if (result is ApiResult.Success) onSaved()
    }
}
