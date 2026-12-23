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
internal class DisplayModel(private val api: SerelinaApi, private val settings: LocalSettings, accountId: String, private val householdId: String) : ViewModel() {
    /** Un autre compte, ou un autre foyer, a son propre choix sur cet appareil. */
    private val personSetting = "${SettingKeys.DISPLAYED_PERSON}/$accountId/$householdId"

    var personId by mutableStateOf(settings.read(personSetting))
        private set

    /** `null` : pas encore reçu. */
    var cards by mutableStateOf<TodayCardsPreferences?>(null)
        private set

    /** Les cartes n'ont pas pu être lues, ou leur dernier changement n'a pas été enregistré. */
    var problem by mutableStateOf<ApiProblem?>(null)
        private set

    /** Une seule place : dix appuis pendant un envoi n'en font qu'un de plus, avec le dernier réglage. */
    private val changes = Channel<() -> Unit>(Channel.CONFLATED)
    private val shown = Channel<String>(Channel.CONFLATED)

    /** Le dernier changement de cartes n'est pas arrivé : « Réessayer » le renvoie. */
    private var unsaved: (() -> Unit)? = null

    init {
        load()
        viewModelScope.launch { for (onSaved in changes) save(onSaved) }
        viewModelScope.launch {
            // L'un après l'autre, dans l'ordre des appuis. Un échec ne gêne que les autres appareils : rien à dire ici.
            for (id in shown) api.changeDisplayPreferences(householdId, PatchDisplayPreferencesRequest(displayedPersonId = id))
        }
    }

    /** Au démarrage, à l'ouverture de « Modifier les cartes » (un autre appareil a pu les changer), et par « Réessayer ». */
    fun load() {
        unsaved?.let {
            changes.trySend(it)
            return
        }
        viewModelScope.launch {
            val before = cards
            val result = api.displayPreferences(householdId)
            problem = result.problem
            val known = (result as? ApiResult.Success)?.value ?: return@launch
            personId = personId ?: known.displayedPersonId
            // Un geste fait pendant la lecture l'emporte sur elle.
            if (cards === before) cards = known.todayCards
        }
    }

    fun show(person: MePerson) {
        personId = person.id
        settings.write(personSetting, person.id)
        shown.trySend(person.id)
    }

    /** [onSaved] : Aujourd'hui se recharge, avec le nouvel ordre. */
    fun change(cards: TodayCardsPreferences, onSaved: () -> Unit) {
        this.cards = cards
        unsaved = onSaved
        changes.trySend(onSaved)
    }

    private suspend fun save(onSaved: () -> Unit) {
        val sent = cards
        val result = api.changeDisplayPreferences(householdId, PatchDisplayPreferencesRequest(todayCards = sent))
        problem = result.problem
        if (result !is ApiResult.Success) return
        if (sent === cards) unsaved = null
        onSaved()
    }
}
